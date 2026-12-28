package org.jeecg.common.util;

import cn.hutool.core.collection.CollectionUtil;
import com.alibaba.fastjson.JSONObject;
import com.aliyuncs.DefaultAcsClient;
import com.aliyuncs.IAcsClient;
import com.aliyuncs.dysmsapi.model.v20170525.SendSmsRequest;
import com.aliyuncs.dysmsapi.model.v20170525.SendSmsResponse;
import com.aliyuncs.exceptions.ClientException;
import com.aliyuncs.profile.DefaultProfile;
import com.aliyuncs.profile.IClientProfile;
import org.apache.commons.lang3.StringUtils;
import org.jeecg.common.constant.CommonConstant;
import org.jeecg.common.constant.enums.DySmsEnum;
import org.jeecg.common.exception.JeecgBootException;
import org.jeecg.config.sms.SmsConfigHolder;
import org.jeecg.config.sms.SmsRuntimeConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Map;

public class DySmsHelper {

    private final static Logger logger = LoggerFactory.getLogger(DySmsHelper.class);

    static final String DOMAIN = "dysmsapi.aliyuncs.com";
    private static final String DEFAULT_REGION = "cn-hangzhou";

    public static boolean sendSms(String phone, JSONObject templateParamJson, DySmsEnum dySmsEnum) throws ClientException {
        SmsRuntimeConfig config = SmsConfigHolder.getSmsConfig();
        if (config == null || SmsRuntimeConfig.TYPE_NONE.equals(config.getSendType())) {
            throw new JeecgBootException("未启用短信发送通道，请在第三方配置页面启用阿里云短信或腾讯短信");
        }
        if (CommonConstant.SMS_SEND_TYPE_TENCENT.equals(config.getSendType())) {
            validateParam(templateParamJson, dySmsEnum);
            return TencentSms.sendTencentSms(phone, templateParamJson, config, dySmsEnum);
        }
        if (!CommonConstant.SMS_SEND_TYPE_ALI_YUN.equals(config.getSendType())) {
            throw new JeecgBootException("不支持的短信发送通道：" + config.getSendType());
        }

        String ak = config.getAccessKeyId();
        String sk = config.getAccessKeySecret();
        if (StringUtils.isBlank(ak) || StringUtils.isBlank(sk)) {
            throw new JeecgBootException("阿里云短信 AccessKey 未配置，请配置短信自身密钥或 OSS AccessKey/Secret");
        }
        System.setProperty("sun.net.client.defaultConnectTimeout", "10000");
        System.setProperty("sun.net.client.defaultReadTimeout", "10000");
        String region = StringUtils.isNotBlank(config.getRegion()) ? config.getRegion() : DEFAULT_REGION;
        String endpoint = StringUtils.isNotBlank(config.getEndpoint()) ? config.getEndpoint() : DOMAIN;
        IClientProfile profile = DefaultProfile.getProfile(region, ak, sk);
        IAcsClient acsClient = new DefaultAcsClient(profile);

        validateParam(templateParamJson, dySmsEnum);
        String templateCode = dySmsEnum.getTemplateCode();
        Map<String, String> smsTemplate = config.getTemplateCode();
        if (CollectionUtil.isNotEmpty(smsTemplate) && StringUtils.isNotEmpty(smsTemplate.get(templateCode))) {
            templateCode = smsTemplate.get(templateCode);
        }
        String signName = StringUtils.isNotEmpty(config.getSignature()) ? config.getSignature() : dySmsEnum.getSignName();

        SendSmsRequest request = new SendSmsRequest();
        request.setPhoneNumbers(phone);
        request.setSignName(signName);
        request.setTemplateCode(templateCode);
        request.setTemplateParam(templateParamJson.toJSONString());
        request.setSysEndpoint(endpoint);

        SendSmsResponse sendSmsResponse = acsClient.getAcsResponse(request);
        logger.info("阿里云短信接口返回：Code={}, Message={}, RequestId={}, BizId={}",
                sendSmsResponse.getCode(), sendSmsResponse.getMessage(),
                sendSmsResponse.getRequestId(), sendSmsResponse.getBizId());
        return "OK".equals(sendSmsResponse.getCode());
    }

    private static void validateParam(JSONObject templateParamJson, DySmsEnum dySmsEnum) {
        if (templateParamJson == null) {
            throw new JeecgBootException("短信模板参数不能为空");
        }
        String[] keyArr = dySmsEnum.getKeys().split(",");
        for (String item : keyArr) {
            if (!templateParamJson.containsKey(item)) {
                throw new JeecgBootException("模板缺少参数：" + item);
            }
        }
    }
}
