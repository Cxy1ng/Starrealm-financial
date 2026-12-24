package com.cxy1ng;

import com.cxy1ng.entity.Account;
import com.cxy1ng.entity.Admin;
import com.cxy1ng.entity.Notebook;
import com.cxy1ng.exception.CustomException;
import com.cxy1ng.mapper.AdminMapper;
import com.cxy1ng.mapper.NotebookInteractionMapper;
import com.cxy1ng.mapper.NotebookMapper;
import com.cxy1ng.service.ContentModerationService;
import com.cxy1ng.service.NotebookMediaResolveService;
import com.cxy1ng.service.NotebookService;
import com.cxy1ng.service.NotificationService;
import com.cxy1ng.utils.NotebookContentSanitizer;
import com.cxy1ng.utils.TokenUtils;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class NotebookSecurityAndMediaTest {

    private Account account(Integer id, String username, Integer perm, String role) {
        Account user = new Account();
        user.setId(id);
        user.setUsername(username);
        user.setPerm(perm);
        user.setRole(role);
        return user;
    }

    @Test
    void sanitizerStripsDangerousTagsAndKeepsWhitelistMediaCards() {
        String dirty = """
                <p onclick="alert(1)">消费记录</p>
                <script>evil()</script>
                <iframe src="https://evil.example/a"></iframe>
                <video src="/files/bad.mp4"></video>
                <audio src="/files/bad.mp3"></audio>
                <a href="javascript:alert(2)">bad</a>
                <div data-type="music-card" data-platform="netease" data-song-id="186016" data-title="夜曲" data-artist="周杰伦" data-cover="https://p2.music.126.net/a.jpg"></div>
                <div data-type="video-card" data-platform="bilibili" data-video-id="BV1xx411c7mD" data-page="2" data-title="记账心得"></div>
                <div data-type="video-card" data-platform="youtube" data-video-id="dQw4w9WgXcQ" data-title="Finance Tips"></div>
                <div data-type="video-card" data-platform="evilhost" data-video-id="12345"></div>
                """;
        String clean = NotebookContentSanitizer.sanitizeContentHtml(dirty);
        assertFalse(clean.contains("<script"));
        assertFalse(clean.contains("<iframe"));
        assertFalse(clean.contains("<video"));
        assertFalse(clean.contains("<audio"));
        assertFalse(clean.contains("onclick"));
        assertFalse(clean.contains("javascript:"));
        assertFalse(clean.contains("evilhost"));
        assertTrue(clean.contains("data-song-id=\"186016\""));
        assertTrue(clean.contains("data-platform=\"bilibili\""));
        assertTrue(clean.contains("data-page=\"2\""));
        assertTrue(clean.contains("data-platform=\"youtube\""));
        assertTrue(clean.contains("消费记录"));
    }

    @Test
    void moderationExtractsCardTitlesAndRejectsViolationInsideCard() {
        String spamHtml = "<p>正常正文</p><div data-type=\"music-card\" data-platform=\"netease\" data-song-id=\"12345\" data-title=\"网赌回血上岸专享\" data-artist=\"测试\"></div>";
        String text = NotebookContentSanitizer.extractModerationText(spamHtml);
        assertTrue(text.contains("网赌回血上岸专享"));
        assertNotNull(ContentModerationService.detectViolationReason(text, false));
    }

    @Test
    void mediaDescriptorParsesWhitelistedPlatformsAndRejectsArbitraryUrls() {
        var netease = NotebookMediaResolveService.parseMediaDescriptor("https://music.163.com/#/song?id=186016");
        assertNotNull(netease);
        assertEquals("netease", netease.platform());
        assertEquals("186016", netease.mediaId());

        var bili = NotebookMediaResolveService.parseMediaDescriptor("https://www.bilibili.com/video/BV1xx411c7mD/?p=3");
        assertNotNull(bili);
        assertEquals("bilibili", bili.platform());
        assertEquals("BV1xx411c7mD", bili.mediaId());
        assertEquals("3", bili.page());

        var yt = NotebookMediaResolveService.parseMediaDescriptor("https://youtu.be/dQw4w9WgXcQ?t=10");
        assertNotNull(yt);
        assertEquals("youtube", yt.platform());
        assertEquals("dQw4w9WgXcQ", yt.mediaId());

        assertNull(NotebookMediaResolveService.parseMediaDescriptor("http://127.0.0.1:8080/files/secret.mp3"));
    }

    @Test
    void interactionsSupportVisibilityReactionFavoriteAndReportWithOwnershipGuards() {
        NotebookService service = new NotebookService();
        NotebookMapper nbMapper = Mockito.mock(NotebookMapper.class);
        NotebookInteractionMapper interMapper = Mockito.mock(NotebookInteractionMapper.class);
        AdminMapper adminMapper = Mockito.mock(AdminMapper.class);
        NotificationService notifService = Mockito.mock(NotificationService.class);

        ReflectionTestUtils.setField(service, "notebookMapper", nbMapper);
        ReflectionTestUtils.setField(service, "notebookInteractionMapper", interMapper);
        ReflectionTestUtils.setField(service, "adminMapper", adminMapper);
        ReflectionTestUtils.setField(service, "notificationService", notifService);
        ReflectionTestUtils.setField(service, "contentModerationService", new ContentModerationService());

        Notebook nb = new Notebook();
        nb.setId(9);
        nb.setUserId(1);
        nb.setTitle("年度复盘");
        nb.setVisibility("PUBLIC");
        nb.setIsHidden(0);
        nb.setLikeCount(1);
        nb.setDislikeCount(0);
        nb.setFavoriteCount(1);
        nb.setReportCount(1);
        when(nbMapper.selectById(9)).thenReturn(nb);

        Account bob = account(2, "Bob", 1, "USER");
        Account zirconium = account(1, "Zirconium", 1, "USER");
        Admin admin = new Admin();
        admin.setId(99);
        admin.setUsername("superadmin");
        when(adminMapper.selectAll(any())).thenReturn(List.of(admin));

        try (MockedStatic<TokenUtils> mockedToken = Mockito.mockStatic(TokenUtils.class)) {
            // 用户2点赞、收藏并举报用户1的公开日记
            mockedToken.when(TokenUtils::getCurrentUser).thenReturn(bob);
            when(interMapper.selectReactionType(9, 2)).thenReturn(null);
            Map<String, Object> reactionRes = service.toggleReaction(9, "LIKE");
            assertEquals("LIKE", reactionRes.get("currentReaction"));
            verify(interMapper).upsertReaction(9, 2, "LIKE");
            verify(interMapper).syncNotebookCounters(9);

            when(interMapper.countFavorite(9, 2)).thenReturn(0);
            Map<String, Object> favRes = service.toggleFavorite(9);
            assertEquals(true, favRes.get("favorited"));
            verify(interMapper).insertFavorite(9, 2);

            when(interMapper.countReportByUser(9, 2)).thenReturn(0);
            Map<String, Object> reportRes = service.submitReport(9, List.of("内容违规", "虚假理财误导"), "测试举报细节");
            assertEquals(true, reportRes.get("reported"));
            verify(notifService).notifyAdmin(eq(99), any(), eq("NOTEBOOK"), eq("REPORT"), eq(9), any(), any(), any());

            // 作者本人禁止举报自己
            mockedToken.when(TokenUtils::getCurrentUser).thenReturn(zirconium);
            CustomException selfReportEx = assertThrows(CustomException.class,
                    () -> service.submitReport(9, List.of("其他原因"), "误点"));
            assertEquals(400, selfReportEx.getCode());

            // 私有日记屏蔽非作者
            mockedToken.when(TokenUtils::getCurrentUser).thenReturn(bob);
            nb.setVisibility("PRIVATE");
            assertThrows(CustomException.class, () -> service.selectById(9));
        }
    }

    @Test
    void parseNeteaseAudioJsonSupportsHighBitrateAndGracefulFallback() {
        String highJson = "{\"data\":[{\"id\":518709115,\"url\":\"http://m701.music.126.net/demo.mp3\",\"br\":320000,\"freeTrialInfo\":null}]}";
        Map<String, Object> high = NotebookMediaResolveService.parseNeteaseAudioJson("518709115", highJson);
        assertEquals(true, high.get("playable"));
        assertEquals("https://m701.music.126.net/demo.mp3", high.get("audioUrl"));
        assertEquals("320kbps 极高", high.get("bitrateLabel"));
        assertEquals(false, high.get("freeTrial"));

        String lockedJson = "{\"data\":[{\"id\":186016,\"url\":null,\"br\":0}]}";
        Map<String, Object> locked = NotebookMediaResolveService.parseNeteaseAudioJson("186016", lockedJson);
        assertEquals(false, locked.get("playable"));
        assertEquals("", locked.get("audioUrl"));

        NotebookMediaResolveService resolveService = new NotebookMediaResolveService();
        assertThrows(CustomException.class, () -> resolveService.resolveNeteaseAudioStream("bad-id"));
    }

    @Test
    void brightPresetGradientTokensPassValidationAndRejectArbitraryGradient() {
        NotebookService service = new NotebookService();
        NotebookMapper nbMapper = Mockito.mock(NotebookMapper.class);
        ReflectionTestUtils.setField(service, "notebookMapper", nbMapper);
        ReflectionTestUtils.setField(service, "contentModerationService", new ContentModerationService());
        Account user = account(1, "Zirconium", 1, "USER");

        try (MockedStatic<TokenUtils> mockedToken = Mockito.mockStatic(TokenUtils.class)) {
            mockedToken.when(TokenUtils::getCurrentUser).thenReturn(user);

            Notebook valid = new Notebook();
            valid.setTitle("12月记账小结");
            valid.setCover("gradient:neon-aurora");
            valid.setBanner("gradient:azure-prism");
            valid.setContent("<p>记账复盘正文</p>");
            assertDoesNotThrow(() -> service.add(valid));
            verify(nbMapper).insert(valid);

            Notebook invalid = new Notebook();
            invalid.setTitle("12月记账小结");
            invalid.setCover("gradient:evil-unknown");
            invalid.setContent("<p>正文</p>");
            CustomException ex = assertThrows(CustomException.class, () -> service.add(invalid));
            assertEquals(400, ex.getCode());
        }
    }
}
