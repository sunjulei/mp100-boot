package org.jeecg.modules.appcommon.util;

import com.alibaba.fastjson.JSONObject;
import lombok.extern.slf4j.Slf4j;
import org.jeecg.common.exception.JeecgBootException;
import org.jeecg.common.util.oConvertUtils;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

@Slf4j
@Component
public class WechatMiniAppClient {

    private static final String JSCODE2SESSION_URL = "https://api.weixin.qq.com/sns/jscode2session";

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();

    public JSONObject code2session(String appid, String secret, String jsCode) {
        if (oConvertUtils.isEmpty(appid) || oConvertUtils.isEmpty(secret)) {
            throw new JeecgBootException("小程序 AppID 或 AppSecret 未配置");
        }
        if (oConvertUtils.isEmpty(jsCode)) {
            throw new JeecgBootException("微信登录凭证 code 不能为空");
        }
        String url = JSCODE2SESSION_URL
                + "?appid=" + urlEncode(appid)
                + "&secret=" + urlEncode(secret)
                + "&js_code=" + urlEncode(jsCode)
                + "&grant_type=authorization_code";
        try {
            HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                    .timeout(Duration.ofSeconds(8))
                    .GET()
                    .build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            JSONObject json = JSONObject.parseObject(response.body());
            if (json == null) {
                throw new JeecgBootException("微信接口返回空响应");
            }
            return json;
        } catch (JeecgBootException e) {
            throw e;
        } catch (Exception e) {
            log.error("调用微信 jscode2session 接口失败, appid={}", appid, e);
            throw new JeecgBootException("调用微信接口网络异常：" + e.getMessage());
        }
    }

    public JSONObject code2sessionChecked(String appid, String secret, String jsCode) {
        JSONObject json = code2session(appid, secret, jsCode);
        Integer errcode = json.getInteger("errcode");
        String openid = json.getString("openid");
        if (oConvertUtils.isEmpty(openid)) {
            String errmsg = json.getString("errmsg");
            String friendly = switch (errcode == null ? -1 : errcode) {
                case 40029 -> "登录凭证 code 已过期或无效，请重新发起微信登录";
                case 40163 -> "登录凭证 code 已被使用，请重新发起微信登录";
                case 45011 -> "微信接口访问频率超限，请稍后再试";
                case 40001, 40125 -> "小程序 AppSecret 配置错误，请联系管理员";
                case 40013 -> "小程序 AppID 配置错误，请联系管理员";
                default -> "微信登录失败（" + errcode + ": " + errmsg + "）";
            };
            log.warn("微信 code2session 失败: appid={}, errcode={}, errmsg={}", appid, errcode, errmsg);
            throw new JeecgBootException(friendly);
        }
        return json;
    }

    private String urlEncode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
