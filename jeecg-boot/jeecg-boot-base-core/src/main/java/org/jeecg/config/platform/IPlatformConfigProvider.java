package org.jeecg.config.platform;

import java.util.Map;

public interface IPlatformConfigProvider {

    Map<String, Object> getEnabledConfig(String thirdType);
}
