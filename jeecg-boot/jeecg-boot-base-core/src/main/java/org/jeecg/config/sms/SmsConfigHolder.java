package org.jeecg.config.sms;

import lombok.extern.slf4j.Slf4j;
import org.jeecg.common.util.SpringContextUtils;

@Slf4j
public final class SmsConfigHolder {

    private static volatile ISmsConfigProvider provider;

    private SmsConfigHolder() {
    }

    public static SmsRuntimeConfig getSmsConfig() {
        try {
            if (provider == null && SpringContextUtils.getApplicationContext() != null) {
                provider = SpringContextUtils.getBean(ISmsConfigProvider.class);
            }
            return provider != null ? provider.getSmsConfig() : null;
        } catch (Exception e) {
            log.warn("加载短信配置失败：{}", e.getMessage());
            return null;
        }
    }
}
