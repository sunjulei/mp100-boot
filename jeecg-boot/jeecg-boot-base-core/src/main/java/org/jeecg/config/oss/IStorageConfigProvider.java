package org.jeecg.config.oss;

public interface IStorageConfigProvider {

    void ensureOssConfig();

    void ensureMinioConfig();
}
