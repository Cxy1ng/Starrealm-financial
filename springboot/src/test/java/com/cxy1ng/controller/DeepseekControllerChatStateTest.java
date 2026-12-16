package com.cxy1ng.controller;

import cn.hutool.json.JSONArray;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 验证 AI 对话多窗口同步与删除墓碑防复活逻辑（纯本地测试，不调用任何外部模型接口）
 */
public class DeepseekControllerChatStateTest {

    private JSONObject makeHistoryItem(long id, String title) {
        return JSONUtil.createObj()
                .set("id", id)
                .set("title", title)
                .set("time", "2026-12-17 02:30:00")
                .set("messages", JSONUtil.createArray().set(
                        JSONUtil.createObj().set("role", "user").set("content", "测试问题")
                ));
    }

    private JSONObject makeActiveSession(long sessionId) {
        return JSONUtil.createObj()
                .set("sessionId", sessionId)
                .set("hasStartedChat", true)
                .set("messages", JSONUtil.createArray().set(
                        JSONUtil.createObj().set("role", "user").set("content", "测试问题")
                ));
    }

    @Test
    void testDeletePreventsStaleWindowResurrectionOnUnmountAndEmptyList() {
        Map<String, Object> archivePayload = new HashMap<>();
        archivePayload.put("archiveItem", makeHistoryItem(1001L, "最新测试会话"));
        archivePayload.put("activeSession", makeActiveSession(1001L));
        JSONObject store = DeepseekController.applyChatStateUpdate(new JSONObject(), archivePayload);

        store = DeepseekController.applyDeleteHistorySession(store, "1001");
        Map<String, Object> afterDeleteResp = DeepseekController.buildChatStateResponse(store);
        assertEquals(Boolean.TRUE, afterDeleteResp.get("hasHistoryState"));
        assertEquals(0, ((JSONArray) afterDeleteResp.get("historyList")).size());
        assertNull(afterDeleteResp.get("activeSession"));
        assertTrue(((List<?>) afterDeleteResp.get("deletedIds")).contains("1001"));

        Map<String, Object> stalePayload = new HashMap<>();
        stalePayload.put("historyList", List.of(makeHistoryItem(1001L, "最新测试会话")));
        stalePayload.put("activeSession", makeActiveSession(1001L));
        JSONObject storeAfterStale = DeepseekController.applyChatStateUpdate(store, stalePayload);

        Map<String, Object> finalResp = DeepseekController.buildChatStateResponse(storeAfterStale);
        assertEquals(0, ((JSONArray) finalResp.get("historyList")).size(), "已删会话绝不能被滞后窗口复活");
        assertNull(finalResp.get("activeSession"), "已删会话对应的陈旧 activeSession 也应被过滤为空");
    }

    @Test
    void testArchiveItemUpsertAndDeleteIsolationAcrossSessions() {
        JSONObject store = new JSONObject();

        Map<String, Object> p1 = new HashMap<>();
        p1.put("archiveItem", makeHistoryItem(2001L, "旧会话A"));
        store = DeepseekController.applyChatStateUpdate(store, p1);

        Map<String, Object> p2 = new HashMap<>();
        p2.put("archiveItem", makeHistoryItem(2002L, "新会话B"));
        p2.put("activeSession", makeActiveSession(2002L));
        store = DeepseekController.applyChatStateUpdate(store, p2);

        store = DeepseekController.applyDeleteHistorySession(store, "2002");

        Map<String, Object> staleArchive = new HashMap<>();
        staleArchive.put("archiveItem", makeHistoryItem(2002L, "新会话B"));
        store = DeepseekController.applyChatStateUpdate(store, staleArchive);

        Map<String, Object> resp = DeepseekController.buildChatStateResponse(store);
        JSONArray history = (JSONArray) resp.get("historyList");
        assertEquals(1, history.size());
        assertEquals(2001L, history.getJSONObject(0).getLong("id"));
    }
}
