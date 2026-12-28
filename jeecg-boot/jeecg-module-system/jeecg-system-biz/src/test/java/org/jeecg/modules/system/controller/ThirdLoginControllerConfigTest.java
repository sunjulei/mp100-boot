package org.jeecg.modules.system.controller;

import me.zhyd.oauth.cache.AuthStateCache;
import org.jeecg.modules.system.service.ISysThirdAppConfigService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.util.ReflectionTestUtils;

import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

class ThirdLoginControllerConfigTest {

    private ISysThirdAppConfigService configService;
    private MemoryStateCache stateCache;
    private ThirdLoginController controller;

    @BeforeEach
    void setUp() {
        configService = mock(ISysThirdAppConfigService.class);
        stateCache = new MemoryStateCache();
        controller = new ThirdLoginController();
        ReflectionTestUtils.setField(controller, "appConfigService", configService);
        ReflectionTestUtils.setField(controller, "authStateCache", stateCache);
    }

    @Test
    void unconfiguredOrDisabledLoginIsBlockedAndSourceEscaped() throws Exception {
        when(configService.getEnabledConfig(anyString())).thenReturn(null);
        MockHttpServletResponse response = new MockHttpServletResponse();
        String source = "<script>alert(1)</script>";

        controller.render(source, new MockHttpServletRequest(), response);

        assertNull(response.getRedirectedUrl());
        String body = response.getContentAsString(StandardCharsets.UTF_8);
        assertTrue(body.contains("尚未配置或未启用"));
        assertFalse(body.contains("<script>"));
        assertTrue(body.contains("&lt;script&gt;"));
    }

    @Test
    void enabledLoginRedirectsAndCachesStateUsingDatabaseConfig() throws Exception {
        Map<String, Object> githubConfig = new LinkedHashMap<>();
        githubConfig.put("clientId", "gh-db-client");
        githubConfig.put("clientSecret", "gh-db-secret");
        githubConfig.put("redirectUri", "");
        when(configService.getEnabledConfig("login_github")).thenReturn(githubConfig);

        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/jeecg-boot/sys/thirdLogin/render/github");
        request.setScheme("http");
        request.setServerName("localhost");
        request.setServerPort(8080);
        request.setContextPath("/jeecg-boot");
        MockHttpServletResponse response = new MockHttpServletResponse();

        controller.render("github", request, response);

        String redirectUrl = response.getRedirectedUrl();
        assertNotNull(redirectUrl);
        assertTrue(redirectUrl.contains("gh-db-client"));
        assertFalse(stateCache.values.isEmpty());
    }

    @Test
    void feishuLoginUsesDedicatedLoginConfigWithoutFallbackToImRow() throws Exception {
        when(configService.getEnabledConfig("login_feishu")).thenReturn(null);
        MockHttpServletResponse response = new MockHttpServletResponse();

        controller.render("feishu", new MockHttpServletRequest(), response);

        assertNull(response.getRedirectedUrl());
        assertTrue(response.getContentAsString(StandardCharsets.UTF_8).contains("未配置或未启用"));
        verify(configService, never()).getThirdConfigByThirdType(any(), anyString());
    }

    private static class MemoryStateCache implements AuthStateCache {
        private final Map<String, String> values = new ConcurrentHashMap<>();

        @Override
        public void cache(String key, String value) {
            values.put(key, value);
        }

        @Override
        public void cache(String key, String value, long timeout) {
            values.put(key, value);
        }

        @Override
        public String get(String key) {
            return values.get(key);
        }

        @Override
        public boolean containsKey(String key) {
            return values.containsKey(key);
        }
    }
}
