package org.jeecg.modules.appcommon.service.impl;

import com.alibaba.fastjson.JSONObject;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.apache.shiro.SecurityUtils;
import org.jeecg.common.api.vo.Result;
import org.jeecg.common.exception.JeecgBootException;
import org.jeecg.common.system.vo.LoginUser;
import org.jeecg.common.util.oConvertUtils;
import org.jeecg.modules.appcommon.config.AppCommonProperties;
import org.jeecg.modules.appcommon.entity.MiniApp;
import org.jeecg.modules.appcommon.mapper.MiniAppMapper;
import org.jeecg.modules.appcommon.service.IMiniAppService;
import org.jeecg.modules.appcommon.util.MiniAppCryptoUtil;
import org.jeecg.modules.appcommon.util.WechatMiniAppClient;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.Collection;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class MiniAppServiceImpl extends ServiceImpl<MiniAppMapper, MiniApp> implements IMiniAppService {

    private static final long CACHE_TTL_MS = 60_000L;
    private static final long NULL_CACHE_TTL_MS = 10_000L;

    private final Map<String, CacheEntry> configCache = new ConcurrentHashMap<>();

    @Autowired
    private MiniAppCryptoUtil cryptoUtil;

    @Autowired
    private WechatMiniAppClient wechatClient;

    @Override
    public String nextAppCode() {
        Integer maxNum = baseMapper.selectMaxAppCodeNum();
        int next = (maxNum == null ? 0 : maxNum) + 1;
        return String.format("app%03d", next);
    }

    @Override
    public synchronized MiniApp createMiniApp(MiniApp input) {
        if (input == null || oConvertUtils.isEmpty(input.getAppName()) || oConvertUtils.isEmpty(input.getAppName().trim())) {
            throw new JeecgBootException("小程序名称不能为空");
        }
        String appid = normalizeBlank(input.getWechatAppid());
        if (appid != null && count(new LambdaQueryWrapper<MiniApp>().eq(MiniApp::getWechatAppid, appid)) > 0) {
            throw new JeecgBootException("该 AppID 已被其他小程序档案使用");
        }
        String appCode = nextAppCode();
        int seq = Integer.parseInt(appCode.substring(3));

        MiniApp entity = new MiniApp();
        entity.setAppCode(appCode);
        entity.setAppName(input.getAppName().trim());
        entity.setAppLogo(input.getAppLogo());
        entity.setWechatOriginalId(input.getWechatOriginalId());
        entity.setWechatAppid(appid);
        entity.setWechatSecret(oConvertUtils.isEmpty(normalizeBlank(input.getWechatSecret()))
                ? null : cryptoUtil.encrypt(input.getWechatSecret().trim()));
        entity.setSortNo(input.getSortNo() != null ? input.getSortNo() : seq);
        entity.setStatus(defaultSwitch(input.getStatus()));
        entity.setWxLoginEnabled(defaultSwitch(input.getWxLoginEnabled()));
        entity.setPwdLoginEnabled(defaultSwitch(input.getPwdLoginEnabled()));
        entity.setTokenTtl(input.getTokenTtl());
        entity.setRemark(input.getRemark());
        entity.setDelFlag(0);
        entity.setCreateBy(currentUsername());
        entity.setCreateTime(new Date());
        save(entity);
        evictCache(appCode);
        return maskSecret(entity);
    }

    @Override
    public void updateMiniApp(MiniApp input) {
        if (input == null || oConvertUtils.isEmpty(input.getId())) {
            throw new JeecgBootException("缺少主键 id");
        }
        MiniApp dbApp = getById(input.getId());
        if (dbApp == null) {
            throw new JeecgBootException("未找到对应的小程序档案");
        }
        if (oConvertUtils.isNotEmpty(input.getAppName()) && oConvertUtils.isEmpty(input.getAppName().trim())) {
            throw new JeecgBootException("小程序名称不能为空");
        }
        String newAppid = normalizeBlank(input.getWechatAppid());
        if (newAppid != null && count(new LambdaQueryWrapper<MiniApp>()
                .eq(MiniApp::getWechatAppid, newAppid)
                .ne(MiniApp::getId, dbApp.getId())) > 0) {
            throw new JeecgBootException("该 AppID 已被其他小程序档案使用");
        }

        String secretInput = normalizeBlank(input.getWechatSecret());
        boolean secretUnchanged = secretInput == null || AppCommonProperties.DEFAULT_SECRET_MASK.equals(secretInput);
        String newSecretCipher;
        if (secretUnchanged) {
            newSecretCipher = dbApp.getWechatSecret();
        } else {
            newSecretCipher = cryptoUtil.encrypt(secretInput);
        }

        String oldAppid = dbApp.getWechatAppid();
        boolean appidChanged = !java.util.Objects.equals(oldAppid, newAppid);
        if (appidChanged && secretUnchanged && oConvertUtils.isEmpty(dbApp.getWechatSecret())) {
            throw new JeecgBootException("修改了 AppID，请同时填写对应的 AppSecret");
        }

        String appName = oConvertUtils.isEmpty(input.getAppName()) ? dbApp.getAppName() : input.getAppName().trim();
        lambdaUpdate()
                .eq(MiniApp::getId, dbApp.getId())
                .set(MiniApp::getAppName, appName)
                .set(MiniApp::getAppLogo, input.getAppLogo())
                .set(MiniApp::getWechatOriginalId, input.getWechatOriginalId())
                .set(MiniApp::getWechatAppid, newAppid)
                .set(MiniApp::getWechatSecret, newSecretCipher)
                .set(MiniApp::getSortNo, input.getSortNo() != null ? input.getSortNo() : dbApp.getSortNo())
                .set(MiniApp::getStatus, defaultSwitch(input.getStatus() != null ? input.getStatus() : dbApp.getStatus()))
                .set(MiniApp::getWxLoginEnabled, defaultSwitch(input.getWxLoginEnabled() != null ? input.getWxLoginEnabled() : dbApp.getWxLoginEnabled()))
                .set(MiniApp::getPwdLoginEnabled, defaultSwitch(input.getPwdLoginEnabled() != null ? input.getPwdLoginEnabled() : dbApp.getPwdLoginEnabled()))
                .set(MiniApp::getTokenTtl, input.getTokenTtl())
                .set(MiniApp::getRemark, input.getRemark())
                .set(MiniApp::getUpdateBy, currentUsername())
                .set(MiniApp::getUpdateTime, new Date())
                .update();
        evictCache(dbApp.getAppCode());
    }

    @Override
    public void changeSwitch(String id, String status, String wxLoginEnabled, String pwdLoginEnabled) {
        if (oConvertUtils.isEmpty(id)) {
            throw new JeecgBootException("缺少主键 id");
        }
        validateSwitchValue(status);
        validateSwitchValue(wxLoginEnabled);
        validateSwitchValue(pwdLoginEnabled);
        if (status == null && wxLoginEnabled == null && pwdLoginEnabled == null) {
            throw new JeecgBootException("没有需要修改的开关项");
        }
        MiniApp dbApp = getById(id);
        if (dbApp == null) {
            throw new JeecgBootException("未找到对应的小程序档案");
        }
        var wrapper = lambdaUpdate().eq(MiniApp::getId, id);
        if (status != null) {
            wrapper.set(MiniApp::getStatus, status);
        }
        if (wxLoginEnabled != null) {
            wrapper.set(MiniApp::getWxLoginEnabled, wxLoginEnabled);
        }
        if (pwdLoginEnabled != null) {
            wrapper.set(MiniApp::getPwdLoginEnabled, pwdLoginEnabled);
        }
        wrapper.set(MiniApp::getUpdateBy, currentUsername())
                .set(MiniApp::getUpdateTime, new Date())
                .update();
        evictCache(dbApp.getAppCode());
    }

    @Override
    public void softDeleteByIds(Collection<String> ids) {
        if (ids == null || ids.isEmpty()) {
            return;
        }
        List<MiniApp> list = listByIds(ids);
        if (list.isEmpty()) {
            return;
        }
        List<String> realIds = list.stream().map(MiniApp::getId).toList();
        lambdaUpdate().in(MiniApp::getId, realIds).set(MiniApp::getWechatAppid, null).update();
        removeByIds(realIds);
        for (MiniApp item : list) {
            evictCache(item.getAppCode());
        }
    }

    @Override
    public Result<String> testWechatConfig(String id, String wechatAppid, String wechatSecret) {
        String appid = normalizeBlank(wechatAppid);
        String secretPlain = normalizeBlank(wechatSecret);
        MiniApp dbApp = null;
        if (oConvertUtils.isNotEmpty(id)) {
            dbApp = getById(id);
        }
        if (appid == null && dbApp != null) {
            appid = dbApp.getWechatAppid();
        }
        if (secretPlain == null || AppCommonProperties.DEFAULT_SECRET_MASK.equals(secretPlain)) {
            if (dbApp != null && oConvertUtils.isNotEmpty(dbApp.getWechatSecret())) {
                try {
                    secretPlain = cryptoUtil.decrypt(dbApp.getWechatSecret());
                } catch (Exception e) {
                    return Result.error("库中 AppSecret 解密失败，请重新填写：" + e.getMessage());
                }
            } else {
                return Result.error("请填写 AppSecret");
            }
        }
        if (appid == null) {
            return Result.error("请填写 AppID");
        }
        try {
            JSONObject resp = wechatClient.code2session(appid, secretPlain, "mp100_invalid_code_test");
            Integer errcode = resp.getInteger("errcode");
            if (errcode == null || errcode == 0) {
                return Result.OK("微信配置校验通过", null);
            }
            return switch (errcode) {
                case 40029, 40163 -> Result.OK("AppID 与 AppSecret 校验通过（测试凭证按预期返回 invalid code）", null);
                case 40001, 40125 -> Result.error("AppSecret 不正确，请核对微信公众平台-开发管理中的 AppSecret");
                case 40013 -> Result.error("AppID 不正确，请核对小程序 AppID");
                default -> Result.error("微信接口返回错误：" + errcode + " - " + resp.getString("errmsg"));
            };
        } catch (Exception e) {
            return Result.error("测试失败：" + e.getMessage());
        }
    }

    @Override
    public MiniApp getByAppCodeCached(String appCode) {
        if (oConvertUtils.isEmpty(appCode)) {
            return null;
        }
        long now = System.currentTimeMillis();
        CacheEntry cached = configCache.get(appCode);
        if (cached != null && cached.expireAt > now) {
            return cached.app;
        }
        MiniApp app = getOne(new LambdaQueryWrapper<MiniApp>().eq(MiniApp::getAppCode, appCode), false);
        configCache.put(appCode, new CacheEntry(app, now + (app != null ? CACHE_TTL_MS : NULL_CACHE_TTL_MS)));
        return app;
    }

    @Override
    public void evictCache(String appCode) {
        if (appCode != null) {
            configCache.remove(appCode);
        }
    }

    @Override
    public MiniApp maskSecret(MiniApp miniApp) {
        if (miniApp != null) {
            miniApp.setWechatSecret(oConvertUtils.isEmpty(miniApp.getWechatSecret())
                    ? null : AppCommonProperties.DEFAULT_SECRET_MASK);
        }
        return miniApp;
    }

    private String currentUsername() {
        try {
            Object principal = SecurityUtils.getSubject().getPrincipal();
            if (principal instanceof LoginUser loginUser) {
                return loginUser.getUsername();
            }
        } catch (Exception ignore) {
        }
        return "admin";
    }

    private String normalizeBlank(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private String defaultSwitch(String value) {
        return AppCommonProperties.SWITCH_OFF.equals(value) ? AppCommonProperties.SWITCH_OFF : AppCommonProperties.SWITCH_ON;
    }

    private void validateSwitchValue(String value) {
        if (value != null && !AppCommonProperties.SWITCH_ON.equals(value) && !AppCommonProperties.SWITCH_OFF.equals(value)) {
            throw new JeecgBootException("开关值只能是 '1' 或 '0'");
        }
    }

    private static class CacheEntry {
        private final MiniApp app;
        private final long expireAt;

        private CacheEntry(MiniApp app, long expireAt) {
            this.app = app;
            this.expireAt = expireAt;
        }
    }
}
