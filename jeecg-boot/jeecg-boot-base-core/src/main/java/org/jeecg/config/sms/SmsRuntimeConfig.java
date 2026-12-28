package org.jeecg.config.sms;

import lombok.Data;

import java.io.Serializable;
import java.util.Map;

@Data
public class SmsRuntimeConfig implements Serializable {
    private static final long serialVersionUID = 1L;

    public static final String TYPE_ALIYUN = "aliyun";
    public static final String TYPE_TENCENT = "tencent";
    public static final String TYPE_NONE = "none";

    private String sendType = TYPE_NONE;
    private String endpoint;
    private String region;
    private String accessKeyId;
    private String accessKeySecret;
    private String secretId;
    private String secretKey;
    private String sdkAppId;
    private String signature;
    private Map<String, String> templateCode;
}
