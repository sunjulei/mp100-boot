package org.jeecg.modules.appcommon.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Data
@Component
@ConfigurationProperties(prefix = "miniapp")
public class AppCommonProperties {

    public static final String DEFAULT_SECRET_MASK = "******";

    public static final String SWITCH_ON = "1";

    public static final String SWITCH_OFF = "0";

    private String secretKey = "mp100-miniapp-secret-key-change-in-prod";

    private String tokenHeader = "App-Token";

    private Long defaultTokenTtl = 604800L;
}
