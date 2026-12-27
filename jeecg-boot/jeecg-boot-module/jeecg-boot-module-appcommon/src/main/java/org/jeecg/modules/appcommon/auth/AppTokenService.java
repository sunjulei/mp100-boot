package org.jeecg.modules.appcommon.auth;

import org.jeecg.common.util.RedisUtil;
import org.jeecg.common.util.oConvertUtils;
import org.jeecg.modules.appcommon.config.AppCommonProperties;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@Component
public class AppTokenService {

    private static final String TOKEN_KEY_PREFIX = "app:token:";
    private static final String USER_TOKEN_KEY_PREFIX = "app:user_token:";

    @Autowired
    private RedisUtil redisUtil;

    @Autowired
    private AppCommonProperties properties;

    public String createToken(String appCode, String userId) {
        return createToken(appCode, userId, null, false);
    }

    public String createToken(String appCode, String userId, Integer ttlSeconds) {
        return createToken(appCode, userId, ttlSeconds, false);
    }

    public String createToken(String appCode, String userId, Integer ttlSeconds, boolean singleDevice) {
        if (oConvertUtils.isEmpty(appCode) || oConvertUtils.isEmpty(userId)) {
            throw new IllegalArgumentException("appCode 和 userId 不能为空");
        }
        long ttl = (ttlSeconds != null && ttlSeconds > 0) ? ttlSeconds : properties.getDefaultTokenTtl();
        if (singleDevice) {
            Object oldToken = redisUtil.get(userTokenKey(appCode, userId));
            if (oldToken != null) {
                redisUtil.del(tokenKey(appCode, String.valueOf(oldToken)));
            }
        }
        String token = UUID.randomUUID().toString().replace("-", "");
        redisUtil.set(tokenKey(appCode, token), userId, ttl);
        redisUtil.set(userTokenKey(appCode, userId), token, ttl);
        return token;
    }

    public String getUserId(String appCode, String token) {
        if (oConvertUtils.isEmpty(appCode) || oConvertUtils.isEmpty(token)) {
            return null;
        }
        Object userId = redisUtil.get(tokenKey(appCode, token));
        return userId == null ? null : String.valueOf(userId);
    }

    public void removeToken(String appCode, String token) {
        if (oConvertUtils.isEmpty(appCode) || oConvertUtils.isEmpty(token)) {
            return;
        }
        String userId = getUserId(appCode, token);
        redisUtil.del(tokenKey(appCode, token));
        if (userId != null) {
            String userKey = userTokenKey(appCode, userId);
            Object current = redisUtil.get(userKey);
            if (current != null && token.equals(String.valueOf(current))) {
                redisUtil.del(userKey);
            }
        }
    }

    public void kickOut(String appCode, String userId) {
        if (oConvertUtils.isEmpty(appCode) || oConvertUtils.isEmpty(userId)) {
            return;
        }
        Object token = redisUtil.get(userTokenKey(appCode, userId));
        if (token != null) {
            redisUtil.del(tokenKey(appCode, String.valueOf(token)));
        }
        redisUtil.del(userTokenKey(appCode, userId));
    }

    public Map<String, Object> buildLoginResult(String appCode, String userId, String token, Integer ttlSeconds) {
        long ttl = (ttlSeconds != null && ttlSeconds > 0) ? ttlSeconds : properties.getDefaultTokenTtl();
        Map<String, Object> result = new HashMap<>(8);
        result.put("token", token);
        result.put("tokenHeader", properties.getTokenHeader());
        result.put("userId", userId);
        result.put("appCode", appCode);
        result.put("expire", ttl);
        return result;
    }

    private String tokenKey(String appCode, String token) {
        return TOKEN_KEY_PREFIX + appCode + ":" + token;
    }

    private String userTokenKey(String appCode, String userId) {
        return USER_TOKEN_KEY_PREFIX + appCode + ":" + userId;
    }
}
