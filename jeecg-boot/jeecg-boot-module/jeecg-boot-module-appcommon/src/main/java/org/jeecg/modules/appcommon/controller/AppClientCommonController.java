package org.jeecg.modules.appcommon.controller;

import com.alibaba.fastjson.JSONObject;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.jeecg.common.api.vo.Result;
import org.jeecg.modules.appcommon.annotation.NoAuth;
import org.jeecg.modules.appcommon.auth.AppContext;
import org.jeecg.modules.appcommon.config.AppCommonProperties;
import org.jeecg.modules.appcommon.entity.MiniApp;
import org.jeecg.modules.appcommon.service.IMiniAppService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "C端小程序公共配置")
@RestController
@RequestMapping("/{appCode}/client/common")
public class AppClientCommonController {

    @Autowired
    private IMiniAppService miniAppService;

    @Operation(summary = "获取当前小程序公开配置（登录方式开关等）")
    @NoAuth
    @GetMapping("/config")
    public Result<JSONObject> config() {
        String appCode = AppContext.getAppCode();
        MiniApp miniApp = miniAppService.getByAppCodeCached(appCode);
        JSONObject result = new JSONObject();
        result.put("appCode", appCode);
        result.put("appName", miniApp.getAppName());
        result.put("appLogo", miniApp.getAppLogo());
        result.put("wxLoginEnabled", AppCommonProperties.SWITCH_ON.equals(miniApp.getWxLoginEnabled()));
        result.put("pwdLoginEnabled", AppCommonProperties.SWITCH_ON.equals(miniApp.getPwdLoginEnabled()));
        return Result.OK(result);
    }

    @Operation(summary = "校验 C 端 App-Token 是否有效（需登录）")
    @GetMapping("/checkToken")
    public Result<JSONObject> checkToken() {
        JSONObject result = new JSONObject();
        result.put("valid", true);
        result.put("appCode", AppContext.getAppCode());
        result.put("userId", AppContext.getUserId());
        return Result.OK(result);
    }
}
