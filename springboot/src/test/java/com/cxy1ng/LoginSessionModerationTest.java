package com.cxy1ng;

import com.auth0.jwt.JWT;
import com.cxy1ng.common.enums.PermEnum;
import com.cxy1ng.entity.*;
import com.cxy1ng.exception.CustomException;
import com.cxy1ng.mapper.AdminMapper;
import com.cxy1ng.mapper.BlogMapper;
import com.cxy1ng.mapper.LoginSessionMapper;
import com.cxy1ng.mapper.PlanMapper;
import com.cxy1ng.service.*;
import com.cxy1ng.utils.ClientRequestUtil;
import com.cxy1ng.utils.TokenUtils;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.util.Date;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * GOAL-6 登录设备信任管理与本地规则内容初审单元测试
 */
class LoginSessionModerationTest {

    private Account userAccount(int id, String username) {
        Account acc = new Account();
        acc.setId(id);
        acc.setUsername(username);
        acc.setPerm(PermEnum.USER.getMinPerm());
        acc.setRole(PermEnum.USER.name());
        return acc;
    }

    @Test
    @DisplayName("ClientRequestUtil 能准确解析主流设备浏览器摘要且优先识别 Edge")
    void testDeviceSummaryParser() {
        assertEquals("Windows · Edge", ClientRequestUtil.parseDeviceSummary(
                "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Chrome/131.0.0.0 Safari/537.36 Edg/131.0.0.0"));
        assertEquals("macOS · Safari", ClientRequestUtil.parseDeviceSummary(
                "Mozilla/5.0 (Macintosh; Intel Mac OS X 14_5) AppleWebKit/605.1.15 Version/17.5 Safari/605.1.15"));
        assertEquals("Android · Chrome", ClientRequestUtil.parseDeviceSummary(
                "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 Chrome/128.0.0.0 Mobile Safari/537.36"));
        assertEquals("iPhone · Safari", ClientRequestUtil.parseDeviceSummary(
                "Mozilla/5.0 (iPhone; CPU iPhone OS 17_4 like Mac OS X) AppleWebKit/605.1.15 Mobile/15E148 Safari/604.1"));
        assertEquals("未知设备", ClientRequestUtil.parseDeviceSummary("  "));
    }

    @Test
    @DisplayName("TokenUtils 签发携带自定义 jti 的 JWT 并正确提取")
    void testTokenJtiEmbedding() {
        String customJti = "sess1234567890abcdef";
        String token = TokenUtils.createToken("1-1-USER", "Secret@123", true, customJti);
        assertEquals(customJti, TokenUtils.extractJti(token));
        assertEquals(customJti, JWT.decode(token).getId());
    }

    @Test
    @DisplayName("LoginSessionService 登录时对同设备同 IP 自动替旧且跳过未知设备")
    void testRecordLoginReplacesSameDeviceSession() {
        LoginSessionService service = new LoginSessionService();
        LoginSessionMapper mapper = mock(LoginSessionMapper.class);
        ReflectionTestUtils.setField(service, "loginSessionMapper", mapper);

        Account me = userAccount(10, "alice");
        try (MockedStatic<ClientRequestUtil> reqMock = Mockito.mockStatic(ClientRequestUtil.class)) {
            reqMock.when(ClientRequestUtil::resolveClientIp).thenReturn("127.0.0.1");
            reqMock.when(ClientRequestUtil::resolveUserAgent).thenReturn("EdgeUA");
            reqMock.when(() -> ClientRequestUtil.parseDeviceSummary("EdgeUA")).thenReturn("Windows · Edge");

            service.recordLogin(me, "jti-new-edge", true);
            verify(mapper).revokeSameDeviceActiveSessions(
                    eq("USER"), eq(10), eq("Windows · Edge"), eq("127.0.0.1"),
                    eq("jti-new-edge"), any(Date.class), contains("替换"));
            verify(mapper).insert(any(LoginSession.class));

            // 未知设备不执行跨会话误踢
            reqMock.when(ClientRequestUtil::resolveUserAgent).thenReturn("");
            reqMock.when(() -> ClientRequestUtil.parseDeviceSummary("")).thenReturn("未知设备");
            service.recordLogin(me, "jti-unknown", false);
            verify(mapper, times(1)).revokeSameDeviceActiveSessions(any(), any(), any(), any(), any(), any(), any());
            verify(mapper, times(2)).insert(any(LoginSession.class));
        }
    }

    @Test
    @DisplayName("LoginSessionService 严格拦截已撤销/过期会话并在活跃时按 60s 节流刷新")
    void testValidateAndTouchSession() {
        LoginSessionService service = new LoginSessionService();
        LoginSessionMapper mapper = mock(LoginSessionMapper.class);
        AuditLogService auditLogService = mock(AuditLogService.class);
        ReflectionTestUtils.setField(service, "loginSessionMapper", mapper);
        ReflectionTestUtils.setField(service, "auditLogService", auditLogService);

        // 1. 已被撤销会话抛出明确提示
        LoginSession revoked = new LoginSession();
        revoked.setJti("jti-revoked");
        revoked.setStatus(LoginSessionService.STATUS_REVOKED);
        when(mapper.selectByJti("jti-revoked")).thenReturn(revoked);
        CustomException revEx = assertThrows(CustomException.class, () -> service.validateAndTouch("jti-revoked"));
        assertEquals(401, revEx.getCode());
        assertTrue(revEx.getMsg().contains("撤销"));

        // 2. 活跃且最近活跃超过 60s -> 触发更新 last_active_time
        LoginSession activeStale = new LoginSession();
        activeStale.setJti("jti-active");
        activeStale.setStatus(LoginSessionService.STATUS_ACTIVE);
        activeStale.setLastActiveTime(new Date(System.currentTimeMillis() - 120_000L));
        activeStale.setExpireTime(new Date(System.currentTimeMillis() + 3600_000L));
        when(mapper.selectByJti("jti-active")).thenReturn(activeStale);
        service.validateAndTouch("jti-active");
        verify(mapper, times(1)).updateLastActiveTime(eq("jti-active"), any(Date.class));

        // 3. 活跃但 10 秒前刚刷新过 -> 节流跳过写库
        LoginSession activeFresh = new LoginSession();
        activeFresh.setJti("jti-fresh");
        activeFresh.setStatus(LoginSessionService.STATUS_ACTIVE);
        activeFresh.setLastActiveTime(new Date(System.currentTimeMillis() - 10_000L));
        activeFresh.setExpireTime(new Date(System.currentTimeMillis() + 3600_000L));
        when(mapper.selectByJti("jti-fresh")).thenReturn(activeFresh);
        service.validateAndTouch("jti-fresh");
        verify(mapper, never()).updateLastActiveTime(eq("jti-fresh"), any(Date.class));
    }

    @Test
    @DisplayName("禁止撤销本机当前会话及越权撤销他人会话，可正常撤销本人其他设备并审计留痕")
    void testRevokeSessionBoundaries() {
        LoginSessionService service = new LoginSessionService();
        LoginSessionMapper mapper = mock(LoginSessionMapper.class);
        AuditLogService auditLogService = mock(AuditLogService.class);
        ReflectionTestUtils.setField(service, "loginSessionMapper", mapper);
        ReflectionTestUtils.setField(service, "auditLogService", auditLogService);

        Account me = userAccount(10, "alice");

        LoginSession myCurrent = new LoginSession();
        myCurrent.setId(1);
        myCurrent.setJti("jti-self");
        myCurrent.setAccountType("USER");
        myCurrent.setAccountId(10);
        myCurrent.setStatus(LoginSessionService.STATUS_ACTIVE);

        LoginSession myOther = new LoginSession();
        myOther.setId(2);
        myOther.setJti("jti-other");
        myOther.setAccountType("USER");
        myOther.setAccountId(10);
        myOther.setDeviceName("iPhone · Safari");
        myOther.setClientIp("10.0.0.8");
        myOther.setStatus(LoginSessionService.STATUS_ACTIVE);

        LoginSession someoneElse = new LoginSession();
        someoneElse.setId(3);
        someoneElse.setJti("jti-bob");
        someoneElse.setAccountType("USER");
        someoneElse.setAccountId(99);
        someoneElse.setStatus(LoginSessionService.STATUS_ACTIVE);

        when(mapper.selectById(1)).thenReturn(myCurrent);
        when(mapper.selectById(2)).thenReturn(myOther);
        when(mapper.selectById(3)).thenReturn(someoneElse);
        when(mapper.revokeByIdAndAccount(eq(2), eq("USER"), eq(10), any(Date.class), anyString())).thenReturn(1);
        when(mapper.revokeOtherSessions(eq("USER"), eq(10), eq("jti-self"), any(Date.class), anyString())).thenReturn(1);

        try (MockedStatic<TokenUtils> mocked = Mockito.mockStatic(TokenUtils.class)) {
            mocked.when(TokenUtils::getCurrentUser).thenReturn(me);
            mocked.when(() -> TokenUtils.resolveAccountType(me)).thenReturn("USER");
            mocked.when(TokenUtils::extractCurrentJti).thenReturn("jti-self");

            // 不允许撤销当前正在使用的本机设备
            assertThrows(CustomException.class, () -> service.revokeOtherSessionById(1));
            // 不允许越权撤销他人设备
            CustomException permEx = assertThrows(CustomException.class, () -> service.revokeOtherSessionById(3));
            assertEquals(4002, permEx.getCode());
            // 正常撤销本人其他设备
            service.revokeOtherSessionById(2);
            verify(mapper).revokeByIdAndAccount(eq(2), eq("USER"), eq(10), any(Date.class), anyString());
            verify(auditLogService).record(eq(me), eq("USER"), eq(10), eq("alice"), eq("AUTH"), eq("REVOKE_SESSION"),
                    eq(2), isNull(), contains("iPhone"), anyString(), isNull(), isNull(), eq(false));

            // 一键下线其他全部设备
            int count = service.revokeOtherSessions();
            assertEquals(1, count);
            verify(mapper).revokeOtherSessions(eq("USER"), eq(10), eq("jti-self"), any(Date.class), anyString());
        }
    }

    @Test
    @DisplayName("本地规则内容初审放行常规理财与富文本标签，拦截违规推广及加密敏感词并阻止重发扣次")
    void testContentModerationAndServiceHooks() {
        ContentModerationService moderation = new ContentModerationService();

        // 常规理财表述 + 含本地图片 HTML 标签不应误报
        assertDoesNotThrow(() -> moderation.assertCleanPlain("计划名称", "年度购房首付基金 & Steam 游戏预算 副业收入"));
        assertDoesNotThrow(() -> moderation.assertCleanHtml("博客正文",
                "<p>今日餐饮美食支出 35.5 元，工资发放已到账。</p><img src=\"http://localhost:8080/files/demo.png\" />"));

        // 黑灰产引流与 HTML 包裹违规词直接拦截
        CustomException spamEx = assertThrows(CustomException.class, () ->
                moderation.assertCleanHtml("博客正文", "<p>兼职刷单返利加VX日赚上千，稳赚不赔</p>"));
        assertEquals(400, spamEx.getCode());
        assertTrue(spamEx.getMsg().contains("博客正文"));

        // PlanService 新增与小黑屋重发集成拦截（不落库、不扣重发次数）
        PlanService planService = new PlanService();
        PlanMapper planMapper = mock(PlanMapper.class);
        ReflectionTestUtils.setField(planService, "planMapper", planMapper);
        ReflectionTestUtils.setField(planService, "contentModerationService", moderation);

        Plan hiddenPlan = new Plan();
        hiddenPlan.setId(8);
        hiddenPlan.setUserId(10);
        hiddenPlan.setName("正规计划");
        hiddenPlan.setIsHidden(1);
        hiddenPlan.setRepublishCount(0);
        when(planMapper.selectById(8)).thenReturn(hiddenPlan);

        Plan badRepublish = new Plan();
        badRepublish.setId(8);
        badRepublish.setName("同城约炮日赚万元加VX");
        badRepublish.setMoney(BigDecimal.TEN);

        Account owner = userAccount(10, "alice");
        try (MockedStatic<TokenUtils> mocked = Mockito.mockStatic(TokenUtils.class)) {
            mocked.when(TokenUtils::getCurrentUser).thenReturn(owner);
            assertThrows(CustomException.class, () -> planService.republish(badRepublish));
            verify(planMapper, never()).updateById(any());
            verify(planMapper, never()).restoreHiddenById(anyInt(), anyBoolean());
        }

        // BlogService 新增集成拦截
        BlogService blogService = new BlogService();
        BlogMapper blogMapper = mock(BlogMapper.class);
        AdminMapper adminMapper = mock(AdminMapper.class);
        ReflectionTestUtils.setField(blogService, "blogMapper", blogMapper);
        ReflectionTestUtils.setField(blogService, "adminMapper", adminMapper);
        ReflectionTestUtils.setField(blogService, "contentModerationService", moderation);

        Blog badBlog = new Blog();
        badBlog.setTitle("网赌回血上岸攻略");
        badBlog.setContent("<p>正常记录</p>");
        try (MockedStatic<TokenUtils> mocked = Mockito.mockStatic(TokenUtils.class)) {
            mocked.when(TokenUtils::getCurrentUser).thenReturn(owner);
            assertThrows(CustomException.class, () -> blogService.add(badBlog));
            verify(blogMapper, never()).insert(any());
        }
    }
}
