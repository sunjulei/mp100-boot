package org.jeecg.modules.system.util;

import me.zhyd.oauth.cache.AuthStateCache;
import me.zhyd.oauth.config.AuthConfig;
import me.zhyd.oauth.request.AuthDingTalkRequest;
import me.zhyd.oauth.request.AuthGithubRequest;
import me.zhyd.oauth.request.AuthRequest;
import me.zhyd.oauth.request.AuthWeChatEnterpriseQrcodeRequest;
import me.zhyd.oauth.request.AuthWeChatOpenRequest;
import org.apache.commons.lang3.StringUtils;
import org.jeecg.common.exception.JeecgBootException;
import org.jeecg.modules.system.entity.SysThirdAppConfig;

import java.util.Locale;
import java.util.Map;

public final class ThirdPartyLoginSupport {

    private static final Map<String, String> SOURCE_TO_TYPE = Map.of(
            "GITHUB", "login_github",
            "DINGTALK", "login_dingtalk",
            "WECHAT_OPEN", "login_wechat_open",
            "WECHAT_ENTERPRISE", "login_wechat_enterprise",
            "FEISHU", "login_feishu"
    );

    private ThirdPartyLoginSupport() {
    }

    public static String loginThirdType(String source) {
        return source == null ? null : SOURCE_TO_TYPE.get(source.trim().toUpperCase(Locale.ROOT));
    }

    public static boolean isConfigured(Map<String, Object> config, boolean requireAgentId) {
        if (config == null) {
            return false;
        }
        if (!isValidValue(config.get("clientId")) || !isValidValue(config.get("clientSecret"))) {
            return false;
        }
        return !requireAgentId || isValidValue(config.get("agentId"));
    }

    public static String resolveRedirectUri(Map<String, Object> config, String source, String baseUrl) {
        String configured = config != null && config.get("redirectUri") != null
                ? config.get("redirectUri").toString().trim() : "";
        if (!configured.isEmpty()) {
            return configured;
        }
        String base = baseUrl == null ? "" : baseUrl.replaceAll("/+$", "");
        return base + "/sys/thirdLogin/" + source.toLowerCase(Locale.ROOT) + "/callback";
    }

    public static AuthRequest buildAuthRequest(String source, Map<String, Object> config,
                                               String redirectUri, AuthStateCache stateCache) {
        if (!isConfigured(config, "WECHAT_ENTERPRISE".equalsIgnoreCase(source))) {
            throw new JeecgBootException("第三方登录配置不完整或未启用：" + source);
        }
        boolean ignoreState = Boolean.TRUE.equals(config.get("ignoreCheckState"))
                || "true".equalsIgnoreCase(String.valueOf(config.get("ignoreCheckState")));
        AuthConfig authConfig = AuthConfig.builder()
                .clientId(config.get("clientId").toString().trim())
                .clientSecret(config.get("clientSecret").toString())
                .redirectUri(redirectUri)
                .agentId(config.get("agentId") == null || config.get("agentId").toString().isBlank()
                        ? null : config.get("agentId").toString().trim())
                .ignoreCheckState(ignoreState)
                .build();
        return switch (source.toUpperCase(Locale.ROOT)) {
            case "GITHUB" -> new AuthGithubRequest(authConfig, stateCache);
            case "DINGTALK" -> new AuthDingTalkRequest(authConfig, stateCache);
            case "WECHAT_OPEN" -> new AuthWeChatOpenRequest(authConfig, stateCache);
            case "WECHAT_ENTERPRISE" -> new AuthWeChatEnterpriseQrcodeRequest(authConfig, stateCache);
            default -> throw new JeecgBootException("不支持的第三方登录方式：" + source);
        };
    }

    public static SysThirdAppConfig toFeishuAppConfig(Map<String, Object> config) {
        SysThirdAppConfig result = new SysThirdAppConfig();
        result.setClientId(config.get("clientId") == null ? null : config.get("clientId").toString().trim());
        result.setClientSecret(config.get("clientSecret") == null ? null : config.get("clientSecret").toString());
        result.setTenantId(0);
        result.setStatus(1);
        return result;
    }

    private static boolean isValidValue(Object value) {
        if (value == null) {
            return false;
        }
        String text = value.toString().trim();
        return !text.isEmpty() && !"??".equals(text);
    }
}
