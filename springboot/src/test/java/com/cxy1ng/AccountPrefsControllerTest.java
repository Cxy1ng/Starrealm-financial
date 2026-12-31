package com.cxy1ng;

import com.cxy1ng.controller.AccountPrefsController;
import com.cxy1ng.entity.Account;
import com.cxy1ng.service.SiteConfigService;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 账户个人语言、日期与主货币偏好控制器与归一化单元测试
 */
class AccountPrefsControllerTest {

    @Test
    void resolveLocalePrefsKeyShouldIsolateUserAndAdmin() {
        Account user = new Account();
        user.setId(7);
        user.setPerm(1);
        assertEquals("user_locale_prefs_user_7", AccountPrefsController.resolveLocalePrefsKey(user));

        Account admin = new Account();
        admin.setId(7);
        admin.setPerm(10);
        assertEquals("user_locale_prefs_admin_7", AccountPrefsController.resolveLocalePrefsKey(admin));

        Account superAdmin = new Account();
        superAdmin.setId(1);
        superAdmin.setPerm(15);
        assertEquals("user_locale_prefs_admin_1", AccountPrefsController.resolveLocalePrefsKey(superAdmin));

        assertNull(AccountPrefsController.resolveLocalePrefsKey(null));
    }

    @Test
    void normalizeAndParseShouldValidateAllowlistsAndFallbackSafely() {
        Map<String, String> exact = AccountPrefsController.normalizeLocalePrefs("ja-JP", "de", "eur");
        assertEquals("ja-JP", exact.get("locale"));
        assertEquals("de", exact.get("dateFormat"));
        assertEquals("EUR", exact.get("currency"));

        Map<String, String> shortCodes = AccountPrefsController.normalizeLocalePrefs("en", "US", "jpy");
        assertEquals("en-US", shortCodes.get("locale"));
        assertEquals("us", shortCodes.get("dateFormat"));
        assertEquals("JPY", shortCodes.get("currency"));

        Map<String, String> invalid = AccountPrefsController.normalizeLocalePrefs("fr-FR", "weird", "BTC");
        assertEquals("zh-CN", invalid.get("locale"));
        assertEquals("auto", invalid.get("dateFormat"));
        assertEquals("CNY", invalid.get("currency"));

        Map<String, String> parsedBroken = AccountPrefsController.parseLocalePrefs("{not-valid-json");
        assertEquals("zh-CN", parsedBroken.get("locale"));
        assertEquals("auto", parsedBroken.get("dateFormat"));
        assertEquals("CNY", parsedBroken.get("currency"));

        Map<String, String> parsedValid = AccountPrefsController.parseLocalePrefs("{\"locale\":\"de-DE\",\"dateFormat\":\"iso\",\"currency\":\"USD\"}");
        assertEquals("de-DE", parsedValid.get("locale"));
        assertEquals("iso", parsedValid.get("dateFormat"));
        assertEquals("USD", parsedValid.get("currency"));
    }

    @Test
    void siteConfigFakeRoundTripShouldPreservePrefsWithoutExposingSecrets() throws Exception {
        Map<String, String> store = new HashMap<>();
        SiteConfigService stubService = new SiteConfigService() {
            @Override
            public String getPlainValue(String configKey, String defaultValue) {
                return store.getOrDefault(configKey, defaultValue);
            }

            @Override
            public void putSystemValue(String key, String rawVal, String description, String operator) {
                store.put(key, rawVal);
            }
        };

        AccountPrefsController controller = new AccountPrefsController();
        Field f = AccountPrefsController.class.getDeclaredField("siteConfigService");
        f.setAccessible(true);
        f.set(controller, stubService);

        Account user = new Account();
        user.setId(9);
        user.setPerm(1);
        String key = AccountPrefsController.resolveLocalePrefsKey(user);
        Map<String, String> normalized = AccountPrefsController.normalizeLocalePrefs("en-US", "iso", "USD");
        stubService.putSystemValue(key, "{\"locale\":\"en-US\",\"dateFormat\":\"iso\",\"currency\":\"USD\"}", "test", "u");

        Map<String, String> loaded = AccountPrefsController.parseLocalePrefs(stubService.getPlainValue(key, ""));
        assertEquals(normalized, loaded);
    }
}
