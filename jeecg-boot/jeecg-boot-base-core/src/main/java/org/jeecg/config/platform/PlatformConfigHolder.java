package org.jeecg.config.platform;

import lombok.extern.slf4j.Slf4j;
import org.jeecg.common.util.SpringContextUtils;

import java.util.Map;

@Slf4j
public final class PlatformConfigHolder {

    private static volatile IPlatformConfigProvider provider;

    private PlatformConfigHolder() {
    }

    public static Map<String, Object> getConfig(String thirdType) {
        try {
            if (provider == null && SpringContextUtils.getApplicationContext() != null) {
                provider = SpringContextUtils.getBean(IPlatformConfigProvider.class);
            }
            return provider != null ? provider.getEnabledConfig(thirdType) : null;
        } catch (Exception e) {
            log.warn("读取第三方平台配置失败，thirdType={}：{}", thirdType, e.getMessage());
            return null;
        }
    }
}
