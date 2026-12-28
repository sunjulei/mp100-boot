package org.jeecg.config.oss;

import lombok.extern.slf4j.Slf4j;
import org.jeecg.common.util.SpringContextUtils;

@Slf4j
public final class StorageConfigHolder {

    private static volatile IStorageConfigProvider provider;

    private StorageConfigHolder() {
    }

    public static void ensureOssConfig() {
        IStorageConfigProvider p = getProvider();
        if (p != null) {
            p.ensureOssConfig();
        }
    }

    public static void ensureMinioConfig() {
        IStorageConfigProvider p = getProvider();
        if (p != null) {
            p.ensureMinioConfig();
        }
    }

    private static IStorageConfigProvider getProvider() {
        try {
            if (provider == null && SpringContextUtils.getApplicationContext() != null) {
                provider = SpringContextUtils.getBean(IStorageConfigProvider.class);
            }
            return provider;
        } catch (Exception e) {
            log.debug("存储配置服务尚未就绪：{}", e.getMessage());
            return null;
        }
    }
}
