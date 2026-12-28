package org.jeecg.common.util;

import com.alibaba.fastjson.JSONObject;
import com.tencentcloudapi.common.Credential;
import com.tencentcloudapi.common.exception.TencentCloudSDKException;
import com.tencentcloudapi.common.profile.ClientProfile;
import com.tencentcloudapi.common.profile.HttpProfile;
import com.tencentcloudapi.sms.v20210111.SmsClient;
import com.tencentcloudapi.sms.v20210111.models.SendSmsRequest;
import com.tencentcloudapi.sms.v20210111.models.SendSmsResponse;
import com.tencentcloudapi.sms.v20210111.models.SendStatus;
import org.apache.commons.lang3.StringUtils;
import org.jeecg.common.constant.enums.DySmsEnum;
import org.jeecg.common.exception.JeecgBootException;
import org.jeecg.config.sms.SmsRuntimeConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class TencentSms {

    private final static Logger logger = LoggerFactory.getLogger(TencentSms.class);

    public static boolean sendTencentSms(String phone, JSONObject templateParamJson, SmsRuntimeConfig config, DySmsEnum dySmsEnum) {
        if (config == null || StringUtils.isAnyBlank(config.getSecretId(), config.getSecretKey(), config.getSdkAppId())) {
            throw new JeecgBootException("腾讯短信配置不完整，请先在第三方配置页面填写 SecretId、SecretKey 和短信应用 SdkAppId");
        }
        SmsClient client = getSmsClient(config);
        SendSmsRequest req = buildSendSmsRequest(phone, templateParamJson, dySmsEnum, config);
        try {
            SendSmsResponse resp = client.SendSms(req);
            SendStatus[] statusSet = resp.getSendStatusSet();
            if (statusSet != null && statusSet.length > 0) {
                SendStatus status = statusSet[0];
                if ("Ok".equals(status.getCode())) {
                    logger.info("短信发送成功，手机号：{}", phone);
                    return true;
                }
                logger.error("短信发送失败，手机号：{}，错误码：{}，错误信息：{}", phone, status.getCode(), status.getMessage());
            }
        } catch (TencentCloudSDKException e) {
            logger.error("短信发送失败：{}", e.getMessage());
        }
        return false;
    }

    private static SmsClient getSmsClient(SmsRuntimeConfig config) {
        Credential cred = new Credential(config.getSecretId(), config.getSecretKey());
        HttpProfile httpProfile = new HttpProfile();
        httpProfile.setEndpoint(StringUtils.isNotBlank(config.getEndpoint()) ? config.getEndpoint() : "sms.tencentcloudapi.com");
        ClientProfile clientProfile = new ClientProfile();
        clientProfile.setHttpProfile(httpProfile);
        return new SmsClient(cred, config.getRegion(), clientProfile);
    }

    private static SendSmsRequest buildSendSmsRequest(String phone, JSONObject templateParamJson,
                                                      DySmsEnum dySmsEnum, SmsRuntimeConfig config) {
        SendSmsRequest req = new SendSmsRequest();
        req.setSmsSdkAppId(config.getSdkAppId());
        String signName = StringUtils.isNotEmpty(config.getSignature()) ? config.getSignature() : dySmsEnum.getSignName();
        req.setSignName(signName);
        String templateId = dySmsEnum.getTemplateCode();
        Map<String, String> templateMap = config.getTemplateCode();
        if (templateMap != null && StringUtils.isNotEmpty(templateMap.get(templateId))) {
            templateId = templateMap.get(templateId);
        }
        req.setTemplateId(templateId);
        req.setTemplateParamSet(extractTemplateParams(templateParamJson, dySmsEnum));
        req.setPhoneNumberSet(new String[]{phone});
        return req;
    }

    private static String[] extractTemplateParams(JSONObject templateParamJson, DySmsEnum dySmsEnum) {
        if (templateParamJson == null || templateParamJson.isEmpty()) {
            return new String[0];
        }
        List<String> params = new ArrayList<>();
        if (StringUtils.isNotBlank(dySmsEnum.getKeys())) {
            for (String key : dySmsEnum.getKeys().split(",")) {
                Object value = templateParamJson.get(key);
                params.add(value == null ? "" : value.toString());
            }
        } else {
            for (Object value : templateParamJson.values()) {
                params.add(value == null ? "" : value.toString());
            }
        }
        return params.toArray(new String[0]);
    }
}
