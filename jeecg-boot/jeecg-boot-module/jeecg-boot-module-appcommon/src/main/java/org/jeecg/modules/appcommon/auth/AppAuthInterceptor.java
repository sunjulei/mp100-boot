package org.jeecg.modules.appcommon.auth;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.jeecg.common.api.vo.Result;
import org.jeecg.common.util.oConvertUtils;
import org.jeecg.modules.appcommon.annotation.NoAuth;
import org.jeecg.modules.appcommon.config.AppCommonProperties;
import org.jeecg.modules.appcommon.entity.MiniApp;
import org.jeecg.modules.appcommon.service.IMiniAppService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Slf4j
@Component
public class AppAuthInterceptor implements HandlerInterceptor {

    private static final Pattern APP_PATH_PATTERN = Pattern.compile("^/(app[^/]+)/client(?:/|$)");
    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    @Autowired
    private IMiniAppService miniAppService;

    @Autowired
    private AppTokenService tokenService;

    @Autowired
    private AppCommonProperties properties;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        String servletPath = request.getServletPath();
        Matcher matcher = APP_PATH_PATTERN.matcher(servletPath);
        if (!matcher.find()) {
            AppContext.set(null, null);
            return true;
        }
        String appCode = matcher.group(1);

        MiniApp miniApp = miniAppService.getByAppCodeCached(appCode);
        if (miniApp == null) {
            writeError(response, 404, "小程序未建档或不存在：" + appCode);
            return false;
        }
        if (!AppCommonProperties.SWITCH_ON.equals(miniApp.getStatus())) {
            writeError(response, 403, "小程序已停用，暂时无法访问");
            return false;
        }

        if (isNoAuth(handler)) {
            AppContext.set(appCode, null);
            return true;
        }

        String token = request.getHeader(properties.getTokenHeader());
        if (oConvertUtils.isEmpty(token)) {
            token = request.getHeader("App-Token");
        }
        if (oConvertUtils.isEmpty(token)) {
            token = request.getParameter("token");
        }
        if (oConvertUtils.isEmpty(token)) {
            writeError(response, 401, "请先登录");
            return false;
        }

        String userId = tokenService.getUserId(appCode, token);
        if (oConvertUtils.isEmpty(userId)) {
            writeError(response, 401, "登录状态已过期，请重新登录");
            return false;
        }

        AppContext.set(appCode, userId);
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
        AppContext.clear();
    }

    private boolean isNoAuth(Object handler) {
        if (handler instanceof HandlerMethod handlerMethod) {
            NoAuth methodAnno = handlerMethod.getMethodAnnotation(NoAuth.class);
            if (methodAnno != null) {
                return true;
            }
            return handlerMethod.getBeanType().getAnnotation(NoAuth.class) != null;
        }
        return false;
    }

    private void writeError(HttpServletResponse response, int code, String message) throws Exception {
        response.setStatus(code);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.getWriter().write(OBJECT_MAPPER.writeValueAsString(Result.error(code, message)));
    }
}
