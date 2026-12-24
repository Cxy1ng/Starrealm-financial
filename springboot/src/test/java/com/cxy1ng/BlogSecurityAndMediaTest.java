package com.cxy1ng;

import com.cxy1ng.common.config.DatabaseSchemaInitializer;
import com.cxy1ng.entity.Account;
import com.cxy1ng.entity.Admin;
import com.cxy1ng.entity.Blog;
import com.cxy1ng.exception.CustomException;
import com.cxy1ng.mapper.AdminMapper;
import com.cxy1ng.mapper.BlogInteractionMapper;
import com.cxy1ng.mapper.BlogMapper;
import com.cxy1ng.service.BlogMediaResolveService;
import com.cxy1ng.service.BlogService;
import com.cxy1ng.service.ContentModerationService;
import com.cxy1ng.service.NotificationService;
import com.cxy1ng.utils.BlogContentSanitizer;
import com.cxy1ng.utils.TokenUtils;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;
import org.springframework.test.util.ReflectionTestUtils;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class BlogSecurityAndMediaTest {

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
        String clean = BlogContentSanitizer.sanitizeContentHtml(dirty);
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
        String text = BlogContentSanitizer.extractModerationText(spamHtml);
        assertTrue(text.contains("网赌回血上岸专享"));
        assertNotNull(ContentModerationService.detectViolationReason(text, false));
    }

    @Test
    void mediaDescriptorParsesWhitelistedPlatformsAndRejectsArbitraryUrls() {
        var netease = BlogMediaResolveService.parseMediaDescriptor("https://music.163.com/#/song?id=186016");
        assertNotNull(netease);
        assertEquals("netease", netease.platform());
        assertEquals("186016", netease.mediaId());

        var bili = BlogMediaResolveService.parseMediaDescriptor("https://www.bilibili.com/video/BV1xx411c7mD/?p=3");
        assertNotNull(bili);
        assertEquals("bilibili", bili.platform());
        assertEquals("BV1xx411c7mD", bili.mediaId());
        assertEquals("3", bili.page());

        var yt = BlogMediaResolveService.parseMediaDescriptor("https://youtu.be/dQw4w9WgXcQ?t=10");
        assertNotNull(yt);
        assertEquals("youtube", yt.platform());
        assertEquals("dQw4w9WgXcQ", yt.mediaId());

        assertNull(BlogMediaResolveService.parseMediaDescriptor("http://127.0.0.1:8080/files/secret.mp3"));
    }

    @Test
    void interactionsSupportVisibilityReactionFavoriteAndReportWithOwnershipGuards() {
        BlogService service = new BlogService();
        BlogMapper blogMapper = Mockito.mock(BlogMapper.class);
        BlogInteractionMapper interMapper = Mockito.mock(BlogInteractionMapper.class);
        AdminMapper adminMapper = Mockito.mock(AdminMapper.class);
        NotificationService notifService = Mockito.mock(NotificationService.class);

        ReflectionTestUtils.setField(service, "blogMapper", blogMapper);
        ReflectionTestUtils.setField(service, "blogInteractionMapper", interMapper);
        ReflectionTestUtils.setField(service, "adminMapper", adminMapper);
        ReflectionTestUtils.setField(service, "notificationService", notifService);
        ReflectionTestUtils.setField(service, "contentModerationService", new ContentModerationService());

        Blog blog = new Blog();
        blog.setId(9);
        blog.setUserId(1);
        blog.setTitle("年度复盘");
        blog.setVisibility("PUBLIC");
        blog.setIsHidden(0);
        blog.setLikeCount(1);
        blog.setDislikeCount(0);
        blog.setFavoriteCount(1);
        blog.setReportCount(1);
        when(blogMapper.selectById(9)).thenReturn(blog);

        Account bob = account(2, "Bob", 1, "USER");
        Account zirconium = account(1, "Zirconium", 1, "USER");
        Admin admin = new Admin();
        admin.setId(99);
        admin.setUsername("superadmin");
        when(adminMapper.selectAll(any())).thenReturn(List.of(admin));

        try (MockedStatic<TokenUtils> mockedToken = Mockito.mockStatic(TokenUtils.class)) {
            // 用户2点赞、收藏并举报用户1的公开博客
            mockedToken.when(TokenUtils::getCurrentUser).thenReturn(bob);
            when(interMapper.selectReactionType(9, 2)).thenReturn(null);
            Map<String, Object> reactionRes = service.toggleReaction(9, "LIKE");
            assertEquals("LIKE", reactionRes.get("currentReaction"));
            verify(interMapper).upsertReaction(9, 2, "LIKE");
            verify(interMapper).syncBlogCounters(9);

            when(interMapper.countFavorite(9, 2)).thenReturn(0);
            Map<String, Object> favRes = service.toggleFavorite(9);
            assertEquals(true, favRes.get("favorited"));
            verify(interMapper).insertFavorite(9, 2);

            when(interMapper.countReportByUser(9, 2)).thenReturn(0);
            Map<String, Object> reportRes = service.submitReport(9, List.of("内容违规", "虚假理财误导"), "测试举报细节");
            assertEquals(true, reportRes.get("reported"));
            verify(notifService).notifyAdmin(eq(99), any(), eq("BLOG"), eq("REPORT"), eq(9), any(), any(), any());

            // 作者本人禁止举报自己
            mockedToken.when(TokenUtils::getCurrentUser).thenReturn(zirconium);
            CustomException selfReportEx = assertThrows(CustomException.class,
                    () -> service.submitReport(9, List.of("其他原因"), "误点"));
            assertEquals(400, selfReportEx.getCode());

            // 私有博客屏蔽非作者
            mockedToken.when(TokenUtils::getCurrentUser).thenReturn(bob);
            blog.setVisibility("PRIVATE");
            assertThrows(CustomException.class, () -> service.selectById(9));
        }
    }

    @Test
    void parseNeteaseAudioJsonSupportsHighBitrateAndGracefulFallback() {
        String highJson = "{\"data\":[{\"id\":518709115,\"url\":\"http://m701.music.126.net/demo.mp3\",\"br\":320000,\"freeTrialInfo\":null}]}";
        Map<String, Object> high = BlogMediaResolveService.parseNeteaseAudioJson("518709115", highJson);
        assertEquals(true, high.get("playable"));
        assertEquals("https://m701.music.126.net/demo.mp3", high.get("audioUrl"));
        assertEquals("320kbps 极高", high.get("bitrateLabel"));
        assertEquals(false, high.get("freeTrial"));

        String lockedJson = "{\"data\":[{\"id\":186016,\"url\":null,\"br\":0}]}";
        Map<String, Object> locked = BlogMediaResolveService.parseNeteaseAudioJson("186016", lockedJson);
        assertEquals(false, locked.get("playable"));
        assertEquals("", locked.get("audioUrl"));

        BlogMediaResolveService resolveService = new BlogMediaResolveService();
        assertThrows(CustomException.class, () -> resolveService.resolveNeteaseAudioStream("bad-id"));
    }

    @Test
    void brightPresetGradientTokensPassValidationAndRejectArbitraryGradient() {
        BlogService service = new BlogService();
        BlogMapper blogMapper = Mockito.mock(BlogMapper.class);
        ReflectionTestUtils.setField(service, "blogMapper", blogMapper);
        ReflectionTestUtils.setField(service, "contentModerationService", new ContentModerationService());
        Account user = account(1, "Zirconium", 1, "USER");

        try (MockedStatic<TokenUtils> mockedToken = Mockito.mockStatic(TokenUtils.class)) {
            mockedToken.when(TokenUtils::getCurrentUser).thenReturn(user);

            Blog valid = new Blog();
            valid.setTitle("12月理财小结");
            valid.setCover("gradient:neon-aurora");
            valid.setBanner("gradient:azure-prism");
            valid.setContent("<p>复盘正文</p>");
            assertDoesNotThrow(() -> service.add(valid));
            verify(blogMapper).insert(valid);

            Blog invalid = new Blog();
            invalid.setTitle("12月理财小结");
            invalid.setCover("gradient:evil-unknown");
            invalid.setContent("<p>正文</p>");
            CustomException ex = assertThrows(CustomException.class, () -> service.add(invalid));
            assertEquals(400, ex.getCode());
        }
    }

    @Test
    void schemaMigrationRenamesLegacyNotebookTablesAndHistoryIdempotently() throws Exception {
        Set<String> existingTables = new java.util.HashSet<>(Set.of(
                "notebook", "notebook_reaction", "notebook_favorite", "notebook_report", "audit_log", "notification"
        ));
        Set<String> existingCols = new java.util.HashSet<>(Set.of(
                "blog_reaction.notebook_id", "blog_favorite.notebook_id", "blog_report.notebook_id"
        ));
        List<String> executedSqls = new ArrayList<>();

        DataSource ds = mock(DataSource.class);
        Connection conn = mock(Connection.class);
        Statement st = mock(Statement.class);
        when(ds.getConnection()).thenReturn(conn);
        when(conn.createStatement()).thenReturn(st);

        when(st.execute(anyString())).thenAnswer(inv -> {
            String sql = inv.getArgument(0, String.class);
            executedSqls.add(sql);
            if (sql.startsWith("RENAME TABLE `notebook` TO `blog`")) {
                existingTables.remove("notebook");
                existingTables.add("blog");
            } else if (sql.startsWith("RENAME TABLE `notebook_reaction` TO `blog_reaction`")) {
                existingTables.remove("notebook_reaction");
                existingTables.add("blog_reaction");
            } else if (sql.startsWith("RENAME TABLE `notebook_favorite` TO `blog_favorite`")) {
                existingTables.remove("notebook_favorite");
                existingTables.add("blog_favorite");
            } else if (sql.startsWith("RENAME TABLE `notebook_report` TO `blog_report`")) {
                existingTables.remove("notebook_report");
                existingTables.add("blog_report");
            } else if (sql.contains("CHANGE COLUMN `notebook_id` `blog_id`")) {
                String tbl = sql.split("`")[1];
                existingCols.remove(tbl + ".notebook_id");
                existingCols.add(tbl + ".blog_id");
            } else if (sql.contains("ADD COLUMN `")) {
                String[] parts = sql.split("`");
                existingCols.add(parts[1] + "." + parts[3]);
            }
            return false;
        });

        when(conn.prepareStatement(anyString())).thenAnswer(inv -> {
            String sql = inv.getArgument(0, String.class);
            PreparedStatement ps = mock(PreparedStatement.class);
            String[] params = new String[2];
            doAnswer(a -> {
                params[0] = a.getArgument(1, String.class);
                return null;
            }).when(ps).setString(eq(1), anyString());
            doAnswer(a -> {
                params[1] = a.getArgument(1, String.class);
                return null;
            }).when(ps).setString(eq(2), anyString());
            when(ps.executeQuery()).thenAnswer(q -> {
                ResultSet rs = mock(ResultSet.class);
                when(rs.next()).thenReturn(true);
                if (sql.contains("information_schema.TABLES")) {
                    when(rs.getInt(1)).thenReturn(existingTables.contains(params[0]) ? 1 : 0);
                } else {
                    when(rs.getInt(1)).thenReturn(existingCols.contains(params[0] + "." + params[1]) ? 1 : 0);
                }
                return rs;
            });
            return ps;
        });

        DatabaseSchemaInitializer initializer = new DatabaseSchemaInitializer();
        ReflectionTestUtils.setField(initializer, "dataSource", ds);

        // 首次执行：迁移 4 张表 + 3 个外键列 + audit_log/notification 历史 NOTEBOOK 模块记录
        initializer.run(null);
        assertFalse(existingTables.contains("notebook"));
        assertTrue(existingTables.containsAll(Set.of("blog", "blog_reaction", "blog_favorite", "blog_report")));
        assertTrue(existingCols.containsAll(Set.of("blog_reaction.blog_id", "blog_favorite.blog_id", "blog_report.blog_id")));
        assertTrue(executedSqls.stream().anyMatch(s -> s.contains("RENAME TABLE `notebook` TO `blog`")));
        assertTrue(executedSqls.stream().anyMatch(s -> s.contains("CHANGE COLUMN `notebook_id` `blog_id`")));
        assertTrue(executedSqls.stream().anyMatch(s -> s.contains("UPDATE `audit_log`") && s.contains("SET `module` = 'BLOG'")));
        assertTrue(executedSqls.stream().anyMatch(s -> s.contains("UPDATE `notification`") && s.contains("SET `module` = 'BLOG'")));

        // 幂等二次执行：不应再次触发 RENAME TABLE 或 CHANGE COLUMN
        int firstRunCount = executedSqls.size();
        initializer.run(null);
        List<String> secondRunSqls = executedSqls.subList(firstRunCount, executedSqls.size());
        assertFalse(secondRunSqls.stream().anyMatch(s -> s.startsWith("RENAME TABLE")));
        assertFalse(secondRunSqls.stream().anyMatch(s -> s.contains("CHANGE COLUMN")));
    }
}
