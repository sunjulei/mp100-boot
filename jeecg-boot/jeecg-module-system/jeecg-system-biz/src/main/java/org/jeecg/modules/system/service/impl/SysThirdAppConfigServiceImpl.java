package org.jeecg.modules.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.jeecg.common.constant.CommonConstant;
import org.jeecg.common.exception.JeecgBootException;
import org.jeecg.common.util.ConfigCryptoUtil;
import org.jeecg.common.util.MinioUtil;
import org.jeecg.common.util.oss.OssBootUtil;
import org.jeecg.config.mail.MailSenderHolder;
import org.jeecg.config.platform.PlatformConfigChangedEvent;
import org.jeecg.config.sms.SmsRuntimeConfig;
import org.jeecg.modules.jmreport.config.JmReportBaseConfig;
import org.jeecg.modules.system.entity.SysThirdAppConfig;
import org.jeecg.modules.system.mapper.SysThirdAppConfigMapper;
import org.jeecg.modules.system.service.ISysThirdAppConfigService;
import org.jeecg.modules.system.vo.thirdapp.ThirdPlatformConfigVO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.env.Environment;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.net.URI;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;

@Slf4j
@Service
public class SysThirdAppConfigServiceImpl extends ServiceImpl<SysThirdAppConfigMapper, SysThirdAppConfig>
        implements ISysThirdAppConfigService, ApplicationRunner {

    public static final String TYPE_OSS = "oss";
    public static final String TYPE_MINIO = "minio";
    public static final String TYPE_ALIYUN_SMS = "aliyun_sms";
    public static final String TYPE_TENCENT_SMS = "tencent_sms";
    public static final String TYPE_BAIDU_API = "baidu_api";
    public static final String TYPE_GAODE_MAP = "gaode_map";
    public static final String TYPE_MAIL = "mail";
    public static final String TYPE_AI_DEFAULT_CHAT = "ai_default_chat";
    public static final String TYPE_AI_DEFAULT_EMBED = "ai_default_embed";
    public static final String TYPE_AI_MODEL_DRAW = "ai_model_draw";
    public static final String TYPE_AI_MODEL_PIC_DRAW = "ai_model_pic_draw";
    public static final String TYPE_AI_MODEL_VOICE = "ai_model_voice";
    public static final String TYPE_AI_MODEL_VIDEO = "ai_model_video";
    public static final String TYPE_BRAVE_SEARCH = "brave_search";
    public static final String TYPE_PGVECTOR_STORE = "pgvector_store";

    private static final Set<String> AI_MODEL_API_TYPES = Set.of(
            TYPE_AI_DEFAULT_CHAT, TYPE_AI_DEFAULT_EMBED, TYPE_AI_MODEL_DRAW, TYPE_AI_MODEL_PIC_DRAW, TYPE_AI_MODEL_VIDEO);

    private static final Set<String> LOGIN_CONFIG_TYPES = Set.of(
            "login_github", "login_dingtalk", "login_wechat_open", "login_wechat_enterprise", "login_feishu");
    private static final Set<String> LOGIN_ENTERPRISE_TYPES = Set.of("login_wechat_enterprise");

    private static final int GLOBAL_TENANT_ID = 0;
    private static final long CACHE_TTL_MS = 5_000L;
    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();
    private static final TypeReference<Map<String, Object>> MAP_TYPE = new TypeReference<>() { };
    private static final Pattern TYPE_PATTERN = Pattern.compile("^[a-z][a-z0-9_]{1,63}$");
    private static final Set<String> RESERVED_IM_TYPES = Set.of("dingtalk", "wechat_enterprise", "feishu");
    private static final Set<String> SECRET_KEYS = Set.of(
            "secretKey", "accessKeySecret", "clientSecret", "apiSecret", "secret", "password", "privateKey");
    private static final List<String> REQUIRED_SMS_TEMPLATE_KEYS = List.of(
            "SMS_175435174", "SMS_465391221", "SMS_175430166");

    @Autowired
    private SysThirdAppConfigMapper configMapper;
    @Autowired
    private ConfigCryptoUtil cryptoUtil;
    @Autowired
    private Environment environment;
    @Autowired(required = false)
    private JmReportBaseConfig jmReportBaseConfig;
    @Autowired
    private ApplicationEventPublisher eventPublisher;

    private final Object ossLock = new Object();
    private final Object minioLock = new Object();
    private final Object smsLock = new Object();
    private volatile long ossLoadedAt;
    private volatile long minioLoadedAt;
    private volatile long smsLoadedAt;
    private volatile ResolvedConfig ossSnapshot;
    private volatile ResolvedConfig minioSnapshot;
    private volatile SmsRuntimeConfig smsSnapshot;

    @Override
    public List<SysThirdAppConfig> getThirdConfigListByThirdType(int tenantId) {
        return configMapper.getThirdConfigListByThirdType(tenantId);
    }

    @Override
    public SysThirdAppConfig getThirdConfigByThirdType(Integer tenantId, String thirdType) {
        return configMapper.getThirdConfigByThirdType(tenantId, thirdType);
    }

    @Override
    public List<SysThirdAppConfig> getThirdAppConfigByClientId(String clientId) {
        if (StringUtils.isBlank(clientId)) {
            return Collections.emptyList();
        }
        return configMapper.selectList(new LambdaQueryWrapper<SysThirdAppConfig>()
                .eq(SysThirdAppConfig::getClientId, clientId));
    }

    @Override
    public Map<String, Object> getEnabledConfig(String thirdType) {
        validatePlatformType(thirdType);
        SysThirdAppConfig row = findEnabledRow(thirdType);
        return row == null ? null : toPlainMap(row);
    }

    @Override
    public ThirdPlatformConfigVO getPlatformConfig(String thirdType) {
        validatePlatformType(thirdType);
        SysThirdAppConfig row = findRow(thirdType);
        Map<String, Object> config = row == null ? defaultPlatformConfig(thirdType) : readRawMap(row);
        Map<String, Boolean> secretConfigured = new LinkedHashMap<>();
        for (Map.Entry<String, Object> entry : new ArrayList<>(config.entrySet())) {
            if (SECRET_KEYS.contains(entry.getKey())) {
                String storedValue = entry.getValue() == null ? "" : entry.getValue().toString();
                secretConfigured.put(entry.getKey(), StringUtils.isNotBlank(storedValue));
                config.put(entry.getKey(), "");
            }
        }
        ThirdPlatformConfigVO result = new ThirdPlatformConfigVO();
        result.setThirdType(thirdType);
        result.setTenantId(GLOBAL_TENANT_ID);
        result.setStatus(row != null && row.getStatus() != null ? row.getStatus()
                : (TYPE_OSS.equals(thirdType) || TYPE_MINIO.equals(thirdType) ? 1 : 0));
        result.setConfig(config);
        result.setSecretConfigured(secretConfigured);
        if (row != null) {
            result.setId(row.getId());
        }
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public synchronized void savePlatformConfig(ThirdPlatformConfigVO input) {
        if (input == null) {
            throw new JeecgBootException("配置参数不能为空");
        }
        String type = input.getThirdType();
        validatePlatformType(type);
        int status = input.getStatus() == null ? 1 : input.getStatus();
        if (status != 0 && status != 1) {
            throw new JeecgBootException("启用状态只能为0或1");
        }

        SysThirdAppConfig existing = findRow(type);
        Map<String, Object> oldRawMap = readRawMap(existing);
        Map<String, Object> config = new LinkedHashMap<>();
        if (input.getConfig() != null) {
            config.putAll(input.getConfig());
        }
        config.remove("id");
        config.remove("tenantId");
        config.remove("thirdType");
        config.remove("status");
        config.remove("secretConfigured");

        switch (type) {
            case TYPE_OSS -> normalizeOss(config, oldRawMap);
            case TYPE_MINIO -> normalizeMinio(config, oldRawMap);
            case TYPE_ALIYUN_SMS -> normalizeAliyunSms(config, oldRawMap, status);
            case TYPE_TENCENT_SMS -> normalizeTencentSms(config, oldRawMap, status);
            case TYPE_BAIDU_API -> normalizeBaiduApi(config, oldRawMap, status);
            case TYPE_GAODE_MAP -> normalizeGaodeMap(config, oldRawMap, status);
            case TYPE_MAIL -> normalizeMail(config, oldRawMap, status);
            case TYPE_BRAVE_SEARCH -> normalizeBraveSearch(config, oldRawMap, status);
            case TYPE_PGVECTOR_STORE -> normalizePgvector(config, oldRawMap, status);
            case TYPE_AI_MODEL_VOICE -> {
                normalizeAiModelFields(type, config, oldRawMap, status);
                normalizeAiVoiceFields(config);
            }
            default -> {
                if (AI_MODEL_API_TYPES.contains(type)) {
                    normalizeAiModelFields(type, config, oldRawMap, status);
                    config.remove("voice");
                    config.remove("speed");
                    config.remove("volume");
                } else if (LOGIN_CONFIG_TYPES.contains(type)) {
                    normalizeLoginConfig(type, config, oldRawMap, status);
                } else {
                    encryptGenericSecrets(config, oldRawMap);
                }
            }
        }

        String configJson = writeJson(config);
        if (configJson.length() > 100_000) {
            throw new JeecgBootException("配置内容过大");
        }

        Date now = new Date();
        SysThirdAppConfig row = existing == null ? new SysThirdAppConfig() : existing;
        if (existing == null) {
            row.setTenantId(GLOBAL_TENANT_ID);
            row.setThirdType(type);
            row.setCreateTime(now);
        }
        row.setStatus(status);
        row.setConfigJson(configJson);
        row.setUpdateTime(now);
        if (existing == null) {
            insertRow(row);
        } else {
            updateRow(row);
        }

        if (CommonConstant.SMS_SEND_TYPE_ALI_YUN.equals(typeToSmsProvider(type)) && status == 1) {
            disableOtherSmsChannel(TYPE_TENCENT_SMS);
        } else if (CommonConstant.SMS_SEND_TYPE_TENCENT.equals(typeToSmsProvider(type)) && status == 1) {
            disableOtherSmsChannel(TYPE_ALIYUN_SMS);
        }

        SysThirdAppConfig savedRow = row;
        Runnable cacheRefresh = () -> applySavedCaches(type, status, savedRow);
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    cacheRefresh.run();
                }
            });
        } else {
            cacheRefresh.run();
        }
    }

    @Override
    public void ensureOssConfig() {
        long now = System.currentTimeMillis();
        if (now - ossLoadedAt < CACHE_TTL_MS) {
            return;
        }
        synchronized (ossLock) {
            if (System.currentTimeMillis() - ossLoadedAt < CACHE_TTL_MS) {
                return;
            }
            try {
                SysThirdAppConfig row = findEnabledRow(TYPE_OSS);
                ResolvedConfig resolved = row == null ? null : toResolved(toPlainMap(row));
                if (!Objects.equals(resolved, ossSnapshot) || ossLoadedAt == 0) {
                    applyOss(resolved);
                    ossSnapshot = resolved;
                }
            } catch (Exception e) {
                log.warn("从第三方配置表加载OSS配置失败：{}", e.getMessage());
            } finally {
                ossLoadedAt = System.currentTimeMillis();
            }
        }
    }

    @Override
    public void ensureMinioConfig() {
        long now = System.currentTimeMillis();
        if (now - minioLoadedAt < CACHE_TTL_MS) {
            return;
        }
        synchronized (minioLock) {
            if (System.currentTimeMillis() - minioLoadedAt < CACHE_TTL_MS) {
                return;
            }
            try {
                SysThirdAppConfig row = findEnabledRow(TYPE_MINIO);
                ResolvedConfig resolved = row == null ? null : toResolved(toPlainMap(row));
                if (!Objects.equals(resolved, minioSnapshot) || minioLoadedAt == 0) {
                    applyMinio(resolved);
                    minioSnapshot = resolved;
                }
            } catch (Exception e) {
                log.warn("从第三方配置表加载MinIO配置失败：{}", e.getMessage());
            } finally {
                minioLoadedAt = System.currentTimeMillis();
            }
        }
    }

    @Override
    public SmsRuntimeConfig getSmsConfig() {
        long now = System.currentTimeMillis();
        if (smsSnapshot != null && now - smsLoadedAt < CACHE_TTL_MS) {
            return smsSnapshot;
        }
        synchronized (smsLock) {
            if (smsSnapshot != null && System.currentTimeMillis() - smsLoadedAt < CACHE_TTL_MS) {
                return smsSnapshot;
            }
            try {
                smsSnapshot = buildSmsRuntimeConfig();
            } catch (Exception e) {
                log.warn("从第三方配置表加载短信配置失败：{}", e.getMessage());
                if (smsSnapshot == null) {
                    smsSnapshot = new SmsRuntimeConfig();
                }
            } finally {
                smsLoadedAt = System.currentTimeMillis();
            }
            return smsSnapshot;
        }
    }

    protected SysThirdAppConfig findRow(String thirdType) {
        List<SysThirdAppConfig> rows = queryRows(GLOBAL_TENANT_ID, thirdType, null);
        return rows == null || rows.isEmpty() ? null : rows.get(0);
    }

    protected SysThirdAppConfig findEnabledRow(String thirdType) {
        List<SysThirdAppConfig> rows = queryRows(GLOBAL_TENANT_ID, thirdType, 1);
        return rows == null || rows.isEmpty() ? null : rows.get(0);
    }

    protected List<SysThirdAppConfig> queryRows(Integer tenantId, String thirdType, Integer status) {
        LambdaQueryWrapper<SysThirdAppConfig> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SysThirdAppConfig::getTenantId, tenantId)
                .eq(SysThirdAppConfig::getThirdType, thirdType);
        if (status != null) {
            wrapper.eq(SysThirdAppConfig::getStatus, status);
        }
        wrapper.orderByDesc(SysThirdAppConfig::getUpdateTime).last("LIMIT 1");
        return configMapper.selectList(wrapper);
    }

    protected void insertRow(SysThirdAppConfig row) {
        configMapper.insert(row);
    }

    protected void updateRow(SysThirdAppConfig row) {
        configMapper.updateById(row);
    }

    private void disableOtherSmsChannel(String otherType) {
        SysThirdAppConfig other = findRow(otherType);
        if (other != null && Integer.valueOf(1).equals(other.getStatus())) {
            other.setStatus(0);
            other.setUpdateTime(new Date());
            updateRow(other);
        }
    }

    private void invalidateSmsCache() {
        synchronized (smsLock) {
            smsLoadedAt = 0;
        }
    }

    private void refreshSmsCacheNow() {
        synchronized (smsLock) {
            smsSnapshot = buildSmsRuntimeConfig();
            smsLoadedAt = System.currentTimeMillis();
        }
    }

    private SmsRuntimeConfig buildSmsRuntimeConfig() {
        SysThirdAppConfig tencentRow = findEnabledRow(TYPE_TENCENT_SMS);
        if (tencentRow != null) {
            Map<String, Object> map = toPlainMap(tencentRow);
            SmsRuntimeConfig result = new SmsRuntimeConfig();
            result.setSendType(SmsRuntimeConfig.TYPE_TENCENT);
            result.setSecretId(str(map.get("secretId")));
            result.setSecretKey(str(map.get("secretKey")));
            result.setSdkAppId(str(map.get("sdkAppId")));
            result.setEndpoint(defaultIfBlank(str(map.get("endpoint")), "sms.tencentcloudapi.com"));
            result.setRegion(defaultIfBlank(str(map.get("region")), "ap-beijing"));
            result.setSignature(str(map.get("signature")));
            result.setTemplateCode(toStringMap(map.get("templateCode")));
            return result;
        }

        SysThirdAppConfig aliyunRow = findEnabledRow(TYPE_ALIYUN_SMS);
        if (aliyunRow != null) {
            Map<String, Object> map = toPlainMap(aliyunRow);
            String accessKeyId = str(map.get("accessKeyId"));
            String accessKeySecret = str(map.get("accessKeySecret"));
            if (StringUtils.isBlank(accessKeyId) || StringUtils.isBlank(accessKeySecret)) {
                Map<String, Object> ossMap = toPlainMap(findRow(TYPE_OSS));
                accessKeyId = str(ossMap.get("accessKey"));
                accessKeySecret = str(ossMap.get("secretKey"));
            }
            SmsRuntimeConfig result = new SmsRuntimeConfig();
            result.setSendType(SmsRuntimeConfig.TYPE_ALIYUN);
            result.setAccessKeyId(accessKeyId);
            result.setAccessKeySecret(accessKeySecret);
            result.setRegion(defaultIfBlank(str(map.get("region")), "cn-hangzhou"));
            result.setEndpoint(defaultIfBlank(str(map.get("endpoint")), "dysmsapi.aliyuncs.com"));
            result.setSignature(str(map.get("signature")));
            result.setTemplateCode(toStringMap(map.get("templateCode")));
            return result;
        }

        return new SmsRuntimeConfig();
    }

    private void normalizeOss(Map<String, Object> config, Map<String, Object> oldRawMap) {
        String endpoint = normalizeOssEndpoint(cleanString(config.get("endpoint")));
        String accessKey = cleanString(config.get("accessKey"));
        String bucketName = cleanString(config.get("bucketName"));
        if (endpoint == null) {
            throw new JeecgBootException("OSS Endpoint 不能为空");
        }
        if (endpoint.contains("/") || endpoint.chars().anyMatch(Character::isWhitespace)) {
            throw new JeecgBootException("OSS Endpoint 只需填写域名（如 oss-cn-beijing.aliyuncs.com），不要带路径");
        }
        if (accessKey == null || bucketName == null) {
            throw new JeecgBootException("AccessKey ID 和 Bucket 名称不能为空");
        }
        config.put("endpoint", endpoint);
        config.put("accessKey", accessKey);
        config.put("bucketName", bucketName);
        config.put("staticDomain", stripTrailingSlash(cleanString(config.get("staticDomain"))));
        mergeSecret(config, oldRawMap, "secretKey", "AccessKey Secret 不能为空");
    }

    private void normalizeMinio(Map<String, Object> config, Map<String, Object> oldRawMap) {
        String endpoint = normalizeMinioUrl(cleanString(config.get("endpoint")));
        String accessKey = cleanString(config.get("accessKey"));
        String bucketName = cleanString(config.get("bucketName"));
        if (endpoint == null) {
            throw new JeecgBootException("MinIO 服务地址不能为空");
        }
        try {
            URI uri = URI.create(endpoint);
            String scheme = uri.getScheme();
            if (uri.getHost() == null || scheme == null
                    || (!"http".equalsIgnoreCase(scheme) && !"https".equalsIgnoreCase(scheme))) {
                throw new IllegalArgumentException("invalid uri");
            }
        } catch (Exception e) {
            throw new JeecgBootException("MinIO 服务地址格式不正确，请填写如 http://127.0.0.1:9000 的地址");
        }
        if (accessKey == null || bucketName == null) {
            throw new JeecgBootException("AccessKey 和 Bucket 名称不能为空");
        }
        config.put("endpoint", endpoint);
        config.put("accessKey", accessKey);
        config.put("bucketName", bucketName);
        config.put("staticDomain", "");
        mergeSecret(config, oldRawMap, "secretKey", "SecretKey / 密码不能为空");
    }

    private void normalizeAliyunSms(Map<String, Object> config, Map<String, Object> oldRawMap, int status) {
        config.put("region", defaultIfBlank(cleanString(config.get("region")), "cn-hangzhou"));
        config.put("endpoint", defaultIfBlank(cleanString(config.get("endpoint")), "dysmsapi.aliyuncs.com"));
        config.put("signature", cleanString(config.get("signature")) == null ? "" : cleanString(config.get("signature")));
        String accessKeyId = cleanString(config.get("accessKeyId")) == null ? "" : cleanString(config.get("accessKeyId"));
        config.put("accessKeyId", accessKeyId);
        config.put("templateCode", toStringMap(config.get("templateCode")));
        Object secretInput = config.get("accessKeySecret");
        String secretText = secretInput == null ? "" : secretInput.toString();
        String storedCipher = str(oldRawMap.get("accessKeySecret"));
        if (StringUtils.isNotBlank(secretText) && !ConfigCryptoUtil.SECRET_MASK.equals(secretText.trim())) {
            config.put("accessKeySecret", cryptoUtil.encryptSecret(secretText));
        } else if (accessKeyId.isEmpty()) {
            config.put("accessKeySecret", "");
        } else {
            config.put("accessKeySecret", storedCipher == null ? "" : storedCipher);
        }

        boolean hasAccessKeyId = StringUtils.isNotBlank(str(config.get("accessKeyId")));
        boolean hasSecretCipher = StringUtils.isNotBlank(str(config.get("accessKeySecret")));
        if (hasAccessKeyId != hasSecretCipher) {
            throw new JeecgBootException("阿里云短信的 AccessKey ID 与 Secret 需同时填写，或同时留空以复用 OSS 密钥");
        }
        if (status == 1 && !hasAccessKeyId) {
            Map<String, Object> ossMap = toPlainMap(findRow(TYPE_OSS));
            if (StringUtils.isBlank(str(ossMap.get("accessKey"))) || StringUtils.isBlank(str(ossMap.get("secretKey")))) {
                throw new JeecgBootException("未配置阿里云短信密钥且 OSS 中也无可用密钥，请先填写短信 AccessKey 或配置 OSS");
            }
        }
    }

    private void normalizeTencentSms(Map<String, Object> config, Map<String, Object> oldRawMap, int status) {
        config.put("endpoint", defaultIfBlank(cleanString(config.get("endpoint")), "sms.tencentcloudapi.com"));
        config.put("region", defaultIfBlank(cleanString(config.get("region")), "ap-beijing"));
        config.put("secretId", cleanString(config.get("secretId")) == null ? "" : cleanString(config.get("secretId")));
        config.put("sdkAppId", cleanString(config.get("sdkAppId")) == null ? "" : cleanString(config.get("sdkAppId")));
        config.put("signature", cleanString(config.get("signature")) == null ? "" : cleanString(config.get("signature")));
        Map<String, String> templateMap = toStringMap(config.get("templateCode"));
        config.put("templateCode", templateMap);
        mergeSecret(config, oldRawMap, "secretKey", status == 1 ? "腾讯短信 SecretKey 不能为空" : null);

        if (status != 1) {
            return;
        }
        if (StringUtils.isAnyBlank(str(config.get("secretId")), str(config.get("sdkAppId")), str(config.get("signature")))) {
            throw new JeecgBootException("请完整填写腾讯短信 SecretId、SdkAppId 和短信签名");
        }
        for (String key : REQUIRED_SMS_TEMPLATE_KEYS) {
            if (StringUtils.isBlank(templateMap.get(key))) {
                throw new JeecgBootException("请完整填写腾讯短信的登录、修改密码和注册模板 ID");
            }
        }
    }

    private void normalizeBaiduApi(Map<String, Object> config, Map<String, Object> oldRawMap, int status) {
        config.put("appId", defaultIfBlank(cleanString(config.get("appId")), ""));
        config.put("apiKey", defaultIfBlank(cleanString(config.get("apiKey")), ""));
        mergeSecret(config, oldRawMap, "secretKey", status == 1 ? "百度 SecretKey 不能为空" : null);
        if (status == 1 && (isInvalidCredential(config.get("appId")) || isInvalidCredential(config.get("apiKey"))
                || isInvalidCredential(config.get("secretKey")))) {
            throw new JeecgBootException("启用百度开放 API 前请完整填写 AppID、API Key 和 Secret Key");
        }
    }

    private void normalizeGaodeMap(Map<String, Object> config, Map<String, Object> oldRawMap, int status) {
        config.put("apiKey", defaultIfBlank(cleanString(config.get("apiKey")), ""));
        mergeSecret(config, oldRawMap, "secretKey", status == 1 ? "高德安全密钥不能为空" : null);
        if (status == 1 && (isInvalidCredential(config.get("apiKey")) || isInvalidCredential(config.get("secretKey")))) {
            throw new JeecgBootException("启用高德地图 API 前请填写 Key 和安全密钥 securityJsCode");
        }
    }

    private void normalizeMail(Map<String, Object> config, Map<String, Object> oldRawMap, int status) {
        String host = defaultIfBlank(cleanString(config.get("host")), "");
        String username = defaultIfBlank(cleanString(config.get("username")), "");
        String from = defaultIfBlank(cleanString(config.get("from")), "");
        Integer port = toNullablePort(config.get("port"));
        boolean timeJobSend = toBooleanValue(config.get("timeJobSend"), false);
        boolean sslEnable = toBooleanValue(config.get("sslEnable"), true);
        boolean smtpAuth = toBooleanValue(config.get("smtpAuth"), true);
        boolean debug = toBooleanValue(config.get("debug"), false);
        String smtpTimeout = defaultIfBlank(cleanString(config.get("smtpTimeout")), "10000");
        try {
            if (Long.parseLong(smtpTimeout) <= 0) {
                throw new NumberFormatException();
            }
        } catch (NumberFormatException e) {
            throw new JeecgBootException("SMTP 超时时间必须是正整数（毫秒）");
        }
        Map<String, String> properties = toStringMap(config.get("properties"));
        for (String key : properties.keySet()) {
            if (key.toLowerCase(Locale.ROOT).contains("password")) {
                throw new JeecgBootException("SMTP 密码请填写在密码字段中，不要放入 properties 扩展参数");
            }
        }

        config.put("host", host);
        config.put("port", port);
        config.put("username", username);
        config.put("from", from);
        config.put("protocol", defaultIfBlank(cleanString(config.get("protocol")), "smtp"));
        config.put("defaultEncoding", defaultIfBlank(cleanString(config.get("defaultEncoding")), "UTF-8"));
        config.put("timeJobSend", timeJobSend);
        config.put("sslEnable", sslEnable);
        config.put("smtpAuth", smtpAuth);
        config.put("smtpTimeout", smtpTimeout);
        config.put("debug", debug);
        config.put("properties", properties);
        mergeSecret(config, oldRawMap, "password", status == 1 && smtpAuth ? "邮箱密码/授权码不能为空" : null);

        if (status == 1) {
            if (StringUtils.isBlank(host)) {
                throw new JeecgBootException("启用邮件配置前请填写 SMTP 服务器地址");
            }
            if (smtpAuth && StringUtils.isBlank(username)) {
                throw new JeecgBootException("开启 SMTP 身份认证时请填写邮箱账号 username");
            }
            if (StringUtils.isBlank(from) && StringUtils.isBlank(username)) {
                throw new JeecgBootException("请填写发件人地址 from 或邮箱账号 username");
            }
        }
    }

    private void normalizeLoginConfig(String type, Map<String, Object> config, Map<String, Object> oldRawMap, int status) {
        String clientId = defaultIfBlank(cleanString(config.get("clientId")), "");
        String redirectUri = defaultIfBlank(cleanString(config.get("redirectUri")), "");
        config.put("clientId", clientId);
        config.put("redirectUri", redirectUri);
        config.put("ignoreCheckState", toBooleanValue(config.get("ignoreCheckState"), false));
        if (LOGIN_ENTERPRISE_TYPES.contains(type)) {
            config.put("agentId", defaultIfBlank(cleanString(config.get("agentId")), ""));
        } else {
            config.remove("agentId");
        }
        mergeSecret(config, oldRawMap, "clientSecret", status == 1 ? "第三方登录 ClientSecret 不能为空" : null);

        if (!redirectUri.isEmpty() && !redirectUri.startsWith("http://") && !redirectUri.startsWith("https://")) {
            throw new JeecgBootException("回调地址 redirectUri 需以 http:// 或 https:// 开头，留空则自动按当前访问地址拼接");
        }
        if (status == 1) {
            if (isInvalidCredential(clientId) || isInvalidCredential(config.get("clientSecret"))) {
                throw new JeecgBootException("启用第三方登录前请填写有效的 ClientId 和 ClientSecret");
            }
            if (LOGIN_ENTERPRISE_TYPES.contains(type) && isInvalidCredential(config.get("agentId"))) {
                throw new JeecgBootException("启用企业微信扫码登录前请填写 AgentId");
            }
        }
    }

    private void normalizeAiModelFields(String type, Map<String, Object> config, Map<String, Object> oldRawMap, int status) {
        config.put("provider", defaultIfBlank(cleanString(config.get("provider")), defaultAiModelProvider(type)));
        config.put("apiHost", defaultIfBlank(cleanString(config.get("apiHost")), ""));
        config.put("model", defaultIfBlank(cleanString(config.get("model")), ""));
        config.put("timeout", toPositiveInt(config.get("timeout"), 60, "请求超时时间"));
        mergeSecret(config, oldRawMap, "secretKey", status == 1 ? "API Key 不能为空" : null);
        if (status == 1 && (isInvalidCredential(config.get("apiHost")) || isInvalidCredential(config.get("model"))
                || isInvalidCredential(config.get("secretKey")))) {
            throw new JeecgBootException("启用模型接口配置前请完整填写接口地址、模型名称和 API Key");
        }
    }

    private void normalizeAiVoiceFields(Map<String, Object> config) {
        config.put("voice", defaultIfBlank(cleanString(config.get("voice")), "tongtong"));
        double speed = toDoubleValue(config.get("speed"), 1.0, "语音倍速");
        if (speed < 0.25 || speed > 4.0) {
            throw new JeecgBootException("语音倍速需在 0.25~4.0 之间");
        }
        config.put("speed", speed);
        config.put("volume", toDoubleValue(config.get("volume"), 0.0, "音量增益"));
    }

    private void normalizeBraveSearch(Map<String, Object> config, Map<String, Object> oldRawMap, int status) {
        config.put("endpoint", defaultIfBlank(cleanString(config.get("endpoint")), "https://api.search.brave.com/res/v1/web/search"));
        int count = toPositiveInt(config.get("count"), 10, "返回结果条数");
        if (count > 20) {
            throw new JeecgBootException("Brave 搜索返回结果条数最大为 20");
        }
        config.put("count", count);
        config.put("timeout", toPositiveInt(config.get("timeout"), 15, "请求超时时间"));
        int cacheExpireMinutes = toNonNegativeInt(config.get("cacheExpireMinutes"), 60, "缓存时长");
        config.put("cacheExpireMinutes", cacheExpireMinutes);
        mergeSecret(config, oldRawMap, "secretKey", status == 1 ? "Brave Search API Key 不能为空" : null);
        if (status == 1 && (isInvalidCredential(config.get("endpoint")) || isInvalidCredential(config.get("secretKey")))) {
            throw new JeecgBootException("启用 Brave 联网搜索前请填写接口地址和 API Key");
        }
    }

    private void normalizePgvector(Map<String, Object> config, Map<String, Object> oldRawMap, int status) {
        String host = defaultIfBlank(cleanString(config.get("host")), "");
        String database = defaultIfBlank(cleanString(config.get("database")), "");
        String user = defaultIfBlank(cleanString(config.get("user")), "");
        String table = defaultIfBlank(cleanString(config.get("table")), "embeddings");
        if (!table.matches("^[a-zA-Z_][a-zA-Z0-9_.]*$")) {
            throw new JeecgBootException("向量表名格式不正确，只能包含字母、数字、下划线（可带 schema 前缀）");
        }
        config.put("host", host);
        Integer portValue = toNullablePort(config.get("port"));
        config.put("port", portValue == null ? 5432 : portValue);
        config.put("database", database);
        config.put("user", user);
        config.put("table", table);
        mergeSecret(config, oldRawMap, "password", status == 1 ? "向量库密码不能为空" : null);
        if (status == 1 && (isInvalidCredential(host) || isInvalidCredential(database) || isInvalidCredential(user)
                || isInvalidCredential(config.get("password")))) {
            throw new JeecgBootException("启用向量库前请完整填写主机、数据库、用户名和密码");
        }
    }

    private int toPositiveInt(Object value, int defaultValue, String label) {
        int result = toIntValue(value, defaultValue, label);
        if (result <= 0) {
            throw new JeecgBootException(label + "必须大于 0");
        }
        return result;
    }

    private int toNonNegativeInt(Object value, int defaultValue, String label) {
        int result = toIntValue(value, defaultValue, label);
        if (result < 0) {
            throw new JeecgBootException(label + "不能小于 0");
        }
        return result;
    }

    private int toIntValue(Object value, int defaultValue, String label) {
        if (value == null || value.toString().isBlank()) {
            return defaultValue;
        }
        try {
            return Integer.parseInt(value.toString().trim());
        } catch (NumberFormatException e) {
            throw new JeecgBootException(label + "必须是整数");
        }
    }

    private double toDoubleValue(Object value, double defaultValue, String label) {
        if (value == null || value.toString().isBlank()) {
            return defaultValue;
        }
        try {
            return Double.parseDouble(value.toString().trim());
        } catch (NumberFormatException e) {
            throw new JeecgBootException(label + "必须是数字");
        }
    }

    private String defaultAiModelProvider(String type) {
        if (TYPE_AI_DEFAULT_CHAT.equals(type)) {
            return "OPENAI";
        }
        return TYPE_AI_MODEL_VOICE.equals(type) || TYPE_AI_MODEL_VIDEO.equals(type) ? "ZHIPU" : "QWEN";
    }

    private String defaultAiModelName(String type) {
        return switch (type) {
            case TYPE_AI_DEFAULT_CHAT -> "deepseek-v4-flash";
            case TYPE_AI_DEFAULT_EMBED -> "text-embedding-v1";
            case TYPE_AI_MODEL_DRAW -> "wan2.2-t2i-flash";
            case TYPE_AI_MODEL_PIC_DRAW -> "wan2.5-i2i-preview";
            case TYPE_AI_MODEL_VOICE -> "glm-tts";
            case TYPE_AI_MODEL_VIDEO -> "cogvideox-3";
            default -> "";
        };
    }

    private String defaultAiModelHost(String type) {
        return switch (type) {
            case TYPE_AI_DEFAULT_CHAT -> "https://api.deepseek.com/v1";
            case TYPE_AI_DEFAULT_EMBED -> "https://dashscope.aliyuncs.com/api/v1/services/";
            case TYPE_AI_MODEL_DRAW, TYPE_AI_MODEL_PIC_DRAW -> "https://dashscope.aliyuncs.com/api/v1/";
            case TYPE_AI_MODEL_VOICE, TYPE_AI_MODEL_VIDEO -> "https://open.bigmodel.cn/api/paas/v4";
            default -> "";
        };
    }

    private void encryptGenericSecrets(Map<String, Object> config, Map<String, Object> oldRawMap) {
        for (String key : new ArrayList<>(config.keySet())) {
            Object value = config.get(key);
            if (SECRET_KEYS.contains(key)) {
                String secret = value == null ? "" : value.toString();
                String storedCipher = str(oldRawMap.get(key));
                if (secret.trim().isEmpty() || ConfigCryptoUtil.SECRET_MASK.equals(secret.trim())) {
                    config.put(key, storedCipher == null ? "" : storedCipher);
                } else {
                    config.put(key, cryptoUtil.encryptSecret(secret));
                }
            }
        }
    }

    private void mergeSecret(Map<String, Object> config, Map<String, Object> oldRawMap,
                             String key, String requiredMessage) {
        Object value = config.get(key);
        String secret = value == null ? "" : value.toString();
        String storedCipher = str(oldRawMap.get(key));
        if (secret.trim().isEmpty() || ConfigCryptoUtil.SECRET_MASK.equals(secret.trim())) {
            if (requiredMessage != null && StringUtils.isBlank(storedCipher)) {
                throw new JeecgBootException(requiredMessage);
            }
            config.put(key, storedCipher == null ? "" : storedCipher);
        } else {
            config.put(key, cryptoUtil.encryptSecret(secret));
        }
    }

    private ResolvedConfig toResolved(Map<String, Object> map) {
        if (map == null || map.isEmpty()) {
            return null;
        }
        return new ResolvedConfig(str(map.get("endpoint")), str(map.get("accessKey")), str(map.get("secretKey")),
                str(map.get("bucketName")), str(map.get("staticDomain")));
    }

    private void applySavedCaches(String type, int status, SysThirdAppConfig row) {
        if (TYPE_OSS.equals(type)) {
            ResolvedConfig resolved = status == 1 ? toResolved(toPlainMap(row)) : null;
            synchronized (ossLock) {
                applyOss(resolved);
                ossSnapshot = resolved;
                ossLoadedAt = System.currentTimeMillis();
            }
            invalidateSmsCache();
        } else if (TYPE_MINIO.equals(type)) {
            ResolvedConfig resolved = status == 1 ? toResolved(toPlainMap(row)) : null;
            synchronized (minioLock) {
                applyMinio(resolved);
                minioSnapshot = resolved;
                minioLoadedAt = System.currentTimeMillis();
            }
        } else if (TYPE_ALIYUN_SMS.equals(type) || TYPE_TENCENT_SMS.equals(type)) {
            refreshSmsCacheNow();
        } else if (TYPE_GAODE_MAP.equals(type)) {
            applyGaodeRuntime(status == 1 ? toPlainMap(row) : null);
        } else if (TYPE_MAIL.equals(type)) {
            MailSenderHolder.invalidateCache();
        }
        if (eventPublisher != null) {
            eventPublisher.publishEvent(new PlatformConfigChangedEvent(this, type));
        }
    }

    private void applyGaodeRuntime(Map<String, Object> config) {
        if (jmReportBaseConfig == null) {
            return;
        }
        if (config == null || StringUtils.isBlank(str(config.get("apiKey")))) {
            jmReportBaseConfig.setGaoDeApi(null);
            return;
        }
        jmReportBaseConfig.setGaoDeApi(new GaodeApiView(str(config.get("apiKey")), str(config.get("secretKey"))));
    }

    private static class GaodeApiView extends org.jeecg.modules.jmreport.config.vo.GaoDeApi {
        GaodeApiView(String apiKey, String secretKey) {
            setApiKey(apiKey);
            setSecretKey(secretKey);
        }

        public String getApiSecret() {
            return getSecretKey();
        }
    }

    private Map<String, Object> defaultPlatformConfig(String type) {
        Map<String, Object> map = new LinkedHashMap<>();
        if (TYPE_OSS.equals(type) || TYPE_MINIO.equals(type)) {
            map.put("endpoint", "");
            map.put("accessKey", "");
            map.put("secretKey", "");
            map.put("bucketName", "");
            map.put("staticDomain", "");
        } else if (TYPE_ALIYUN_SMS.equals(type)) {
            map.put("signature", "");
            map.put("region", "cn-hangzhou");
            map.put("endpoint", "dysmsapi.aliyuncs.com");
            map.put("accessKeyId", "");
            map.put("accessKeySecret", "");
            map.put("templateCode", defaultTemplateMap());
        } else if (TYPE_TENCENT_SMS.equals(type)) {
            map.put("endpoint", "sms.tencentcloudapi.com");
            map.put("secretId", "");
            map.put("secretKey", "");
            map.put("sdkAppId", "");
            map.put("region", "ap-beijing");
            map.put("signature", "");
            map.put("templateCode", defaultTemplateMap());
        } else if (AI_MODEL_API_TYPES.contains(type) || TYPE_AI_MODEL_VOICE.equals(type)) {
            map.put("provider", defaultAiModelProvider(type));
            map.put("model", defaultAiModelName(type));
            map.put("apiHost", defaultAiModelHost(type));
            map.put("secretKey", "");
            map.put("timeout", 60);
            if (TYPE_AI_MODEL_VOICE.equals(type)) {
                map.put("voice", "tongtong");
                map.put("speed", 1.0);
                map.put("volume", 0.0);
            }
        } else if (TYPE_BRAVE_SEARCH.equals(type)) {
            map.put("endpoint", "https://api.search.brave.com/res/v1/web/search");
            map.put("secretKey", "");
            map.put("count", 10);
            map.put("timeout", 15);
            map.put("cacheExpireMinutes", 60);
        } else if (TYPE_PGVECTOR_STORE.equals(type)) {
            map.put("host", "127.0.0.1");
            map.put("port", 5432);
            map.put("database", "postgres");
            map.put("user", "postgres");
            map.put("password", "");
            map.put("table", "embeddings");
        } else if (TYPE_BAIDU_API.equals(type)) {
            map.put("appId", "");
            map.put("apiKey", "");
            map.put("secretKey", "");
        } else if (TYPE_GAODE_MAP.equals(type)) {
            map.put("apiKey", "");
            map.put("secretKey", "");
        } else if (TYPE_MAIL.equals(type)) {
            map.put("host", "");
            map.put("port", 465);
            map.put("username", "");
            map.put("password", "");
            map.put("from", "");
            map.put("protocol", "smtp");
            map.put("defaultEncoding", "UTF-8");
            map.put("timeJobSend", false);
            map.put("sslEnable", true);
            map.put("smtpAuth", true);
            map.put("smtpTimeout", "10000");
            map.put("debug", false);
            map.put("properties", new LinkedHashMap<String, String>());
        } else if (LOGIN_CONFIG_TYPES.contains(type)) {
            map.put("clientId", "");
            map.put("clientSecret", "");
            map.put("redirectUri", "");
            map.put("ignoreCheckState", false);
            if (LOGIN_ENTERPRISE_TYPES.contains(type)) {
                map.put("agentId", "");
            }
        }
        return map;
    }

    private Map<String, String> defaultTemplateMap() {
        Map<String, String> map = new LinkedHashMap<>();
        for (String key : REQUIRED_SMS_TEMPLATE_KEYS) {
            map.put(key, "");
        }
        return map;
    }

    @Override
    public void run(ApplicationArguments args) {
        migrateLegacyEnvironmentConfigs();
        try {
            SysThirdAppConfig gaodeRow = findEnabledRow(TYPE_GAODE_MAP);
            applyGaodeRuntime(gaodeRow == null ? null : toPlainMap(gaodeRow));
        } catch (Exception e) {
            log.warn("初始化高德地图运行时配置失败：{}", e.getMessage());
        }
    }

    protected void migrateLegacyEnvironmentConfigs() {
        if (environment == null) {
            return;
        }
        try {
            migrateLegacyOss();
        } catch (Exception e) {
            log.warn("迁移旧环境 OSS 配置到第三方配置表失败：{}", e.getMessage());
        }
        try {
            migrateLegacyMinio();
        } catch (Exception e) {
            log.warn("迁移旧环境 MinIO 配置到第三方配置表失败：{}", e.getMessage());
        }
        String signature = legacyValue("jeecg.oss.sms-template.signature");
        Map<String, String> templates = legacyTemplateMap();
        String smsType = defaultIfBlank(legacyValue("jeecg.smsSendType"), CommonConstant.SMS_SEND_TYPE_ALI_YUN);
        try {
            if (CommonConstant.SMS_SEND_TYPE_TENCENT.equals(smsType)) {
                migrateLegacyAliyunSms(false, signature, templates);
                migrateLegacyTencentSms(true, signature, templates);
            } else {
                migrateLegacyTencentSms(false, signature, templates);
                migrateLegacyAliyunSms(true, signature, templates);
            }
        } catch (Exception e) {
            log.warn("迁移旧环境短信配置到第三方配置表失败：{}", e.getMessage());
        }
        try {
            migrateLegacyBaiduApi();
        } catch (Exception e) {
            log.warn("迁移旧环境百度开放API配置失败：{}", e.getMessage());
        }
        try {
            migrateLegacyGaodeMap();
        } catch (Exception e) {
            log.warn("迁移旧环境高德地图配置失败：{}", e.getMessage());
        }
        try {
            migrateLegacyMail();
        } catch (Exception e) {
            log.warn("迁移旧环境邮件配置失败：{}", e.getMessage());
        }
        try {
            migrateLegacyLoginProviders();
        } catch (Exception e) {
            log.warn("迁移旧环境第三方登录配置失败：{}", e.getMessage());
        }
        try {
            migrateLegacyAiConfigs();
        } catch (Exception e) {
            log.warn("迁移旧环境AI与向量库配置失败：{}", e.getMessage());
        }
    }

    private void migrateLegacyAiConfigs() {
        Map<String, String> modelPrefixes = new LinkedHashMap<>();
        modelPrefixes.put(TYPE_AI_DEFAULT_CHAT, "jeecg.ai-chat.");
        modelPrefixes.put(TYPE_AI_DEFAULT_EMBED, "jeecg.ai-chat.ai-model-embed.");
        modelPrefixes.put(TYPE_AI_MODEL_DRAW, "jeecg.ai-chat.ai-model-draw.");
        modelPrefixes.put(TYPE_AI_MODEL_PIC_DRAW, "jeecg.ai-chat.ai-model-pic-draw.");
        modelPrefixes.put(TYPE_AI_MODEL_VOICE, "jeecg.ai-chat.ai-model-voice.");
        modelPrefixes.put(TYPE_AI_MODEL_VIDEO, "jeecg.ai-chat.ai-model-video.");
        for (Map.Entry<String, String> entry : modelPrefixes.entrySet()) {
            String type = entry.getKey();
            String prefix = entry.getValue();
            String apiKey = legacyValue(prefix + "apiKey");
            if (findRow(type) != null || apiKey == null) {
                continue;
            }
            Map<String, Object> map = defaultPlatformConfig(type);
            String model = legacyValue(prefix + "model");
            String host = legacyValue(prefix + "apiHost");
            String provider = legacyValue(prefix + "provider");
            String timeout = legacyValue(prefix + "timeout");
            if (model != null) map.put("model", model);
            if (host != null) map.put("apiHost", host);
            if (provider != null) map.put("provider", provider);
            if (timeout != null) map.put("timeout", toPositiveInt(timeout, 60, "请求超时时间"));
            map.put("secretKey", apiKey);
            if (TYPE_AI_MODEL_VOICE.equals(type)) {
                String voice = legacyValue(prefix + "voice");
                String speed = legacyValue(prefix + "speed");
                String volume = legacyValue(prefix + "volume");
                if (voice != null) map.put("voice", voice);
                if (speed != null) map.put("speed", speed);
                if (volume != null) map.put("volume", volume);
            }
            saveImportedConfigSafely(platformInput(type, 1, map), "AI模型接口-" + type);
            log.info("已将外部遗留AI模型接口配置导入，thirdType={}", type);
        }

        String braveKey = legacyValue("jeecg.ai-rag.brave-search.api-key");
        if (findRow(TYPE_BRAVE_SEARCH) == null && braveKey != null) {
            Map<String, Object> map = defaultPlatformConfig(TYPE_BRAVE_SEARCH);
            map.put("secretKey", braveKey);
            String endpoint = legacyValue("jeecg.ai-rag.brave-search.endpoint");
            String count = legacyValue("jeecg.ai-rag.brave-search.count");
            String timeout = legacyValue("jeecg.ai-rag.brave-search.timeout");
            if (endpoint != null) map.put("endpoint", endpoint);
            if (count != null) map.put("count", toPositiveInt(count, 10, "返回结果条数"));
            if (timeout != null) map.put("timeout", toPositiveInt(timeout, 15, "请求超时时间"));
            saveImportedConfigSafely(platformInput(TYPE_BRAVE_SEARCH, 1, map), "Brave联网搜索");
            log.info("已将外部遗留Brave Search配置导入");
        }

        String pgHost = legacyValue("jeecg.ai-rag.embed-store.host");
        if (findRow(TYPE_PGVECTOR_STORE) == null && pgHost != null) {
            Map<String, Object> map = defaultPlatformConfig(TYPE_PGVECTOR_STORE);
            map.put("host", pgHost);
            String port = legacyValue("jeecg.ai-rag.embed-store.port");
            String database = legacyValue("jeecg.ai-rag.embed-store.database");
            String user = legacyValue("jeecg.ai-rag.embed-store.user");
            String password = legacyValue("jeecg.ai-rag.embed-store.password");
            String table = legacyValue("jeecg.ai-rag.embed-store.table");
            if (port != null) map.put("port", port);
            if (database != null) map.put("database", database);
            if (user != null) map.put("user", user);
            if (password != null) map.put("password", password);
            if (table != null) map.put("table", table);
            int status = password != null ? 1 : 0;
            saveImportedConfigSafely(platformInput(TYPE_PGVECTOR_STORE, status, map), "向量库连接");
            log.info("已将外部遗留向量库连接配置导入");
        }
    }

    private void migrateLegacyOss() {
        if (findRow(TYPE_OSS) != null) {
            return;
        }
        String endpoint = legacyValue("jeecg.oss.endpoint");
        String accessKey = legacyValue("jeecg.oss.accessKey");
        String secretKey = legacyValue("jeecg.oss.secretKey");
        if (endpoint == null && accessKey == null && secretKey == null) {
            return;
        }
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("endpoint", endpoint);
        map.put("accessKey", accessKey);
        map.put("secretKey", secretKey);
        map.put("bucketName", legacyValue("jeecg.oss.bucketName"));
        map.put("staticDomain", legacyValue("jeecg.oss.staticDomain"));
        savePlatformConfig(platformInput(TYPE_OSS, 1, map));
        log.info("已将外部遗留 OSS 配置导入 sys_third_app_config");
    }

    private void migrateLegacyMinio() {
        if (findRow(TYPE_MINIO) != null) {
            return;
        }
        String url = legacyValue("jeecg.minio.minio_url");
        String name = legacyValue("jeecg.minio.minio_name");
        String pass = legacyValue("jeecg.minio.minio_pass");
        if (url == null && name == null && pass == null) {
            return;
        }
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("endpoint", url);
        map.put("accessKey", name);
        map.put("secretKey", pass);
        map.put("bucketName", legacyValue("jeecg.minio.bucketName"));
        savePlatformConfig(platformInput(TYPE_MINIO, 1, map));
        log.info("已将外部遗留 MinIO 配置导入 sys_third_app_config");
    }

    private void migrateLegacyAliyunSms(boolean enable, String signature, Map<String, String> templates) {
        if (findRow(TYPE_ALIYUN_SMS) != null || (signature == null && !hasNonBlankValue(templates))) {
            return;
        }
        Map<String, Object> map = defaultPlatformConfig(TYPE_ALIYUN_SMS);
        map.put("signature", signature == null ? "" : signature);
        map.put("templateCode", templates);
        ThirdPlatformConfigVO input = platformInput(TYPE_ALIYUN_SMS, enable ? 1 : 0, map);
        saveImportedConfigSafely(input, "阿里云短信");
        log.info("已将外部遗留阿里云短信模板配置导入 sys_third_app_config");
    }

    private void migrateLegacyTencentSms(boolean enable, String signature, Map<String, String> templates) {
        String secretId = legacyValue("jeecg.tencent.secretId");
        String sdkAppId = legacyValue("jeecg.tencent.sdkAppId");
        if (findRow(TYPE_TENCENT_SMS) != null || (secretId == null && sdkAppId == null)) {
            return;
        }
        Map<String, Object> map = defaultPlatformConfig(TYPE_TENCENT_SMS);
        map.put("endpoint", legacyValue("jeecg.tencent.endpoint"));
        map.put("secretId", secretId);
        map.put("secretKey", legacyValue("jeecg.tencent.secretKey"));
        map.put("sdkAppId", sdkAppId);
        map.put("region", legacyValue("jeecg.tencent.region"));
        map.put("signature", signature == null ? "" : signature);
        if (!templates.isEmpty()) {
            map.put("templateCode", templates);
        }
        ThirdPlatformConfigVO input = platformInput(TYPE_TENCENT_SMS, enable ? 1 : 0, map);
        saveImportedConfigSafely(input, "腾讯短信");
        log.info("已将外部遗留腾讯短信配置导入 sys_third_app_config");
    }

    private void migrateLegacyBaiduApi() {
        if (findRow(TYPE_BAIDU_API) != null) {
            return;
        }
        String appId = legacyValue("jeecg.baidu-api.app-id");
        String apiKey = legacyValue("jeecg.baidu-api.api-key");
        String secretKey = legacyValue("jeecg.baidu-api.secret-key");
        if (appId == null && apiKey == null && secretKey == null) {
            return;
        }
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("appId", appId);
        map.put("apiKey", apiKey);
        map.put("secretKey", secretKey);
        int status = appId != null && apiKey != null && secretKey != null ? 1 : 0;
        saveImportedConfigSafely(platformInput(TYPE_BAIDU_API, status, map), "百度开放API");
        log.info("已将外部遗留百度开放API配置导入 sys_third_app_config");
    }

    private void migrateLegacyGaodeMap() {
        if (findRow(TYPE_GAODE_MAP) != null) {
            return;
        }
        String apiKey = legacyValue("jeecg.jmreport.gao-de-api.api-key");
        String secretKey = legacyValue("jeecg.jmreport.gao-de-api.secret-key");
        if (apiKey == null && secretKey == null) {
            return;
        }
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("apiKey", apiKey);
        map.put("secretKey", secretKey);
        int status = apiKey != null && secretKey != null ? 1 : 0;
        saveImportedConfigSafely(platformInput(TYPE_GAODE_MAP, status, map), "高德地图API");
        log.info("已将外部遗留高德地图API配置导入 sys_third_app_config");
    }

    private void migrateLegacyMail() {
        if (findRow(TYPE_MAIL) != null) {
            return;
        }
        String host = legacyValue("spring.mail.host");
        String username = legacyValue("spring.mail.username");
        String password = legacyValue("spring.mail.password");
        if (host == null && username == null && password == null) {
            return;
        }
        Map<String, String> properties = new LinkedHashMap<>();
        for (String key : List.of("mail.smtp.timeout", "mail.smtp.connectiontimeout", "mail.smtp.writetimeout",
                "mail.smtp.auth", "smtp.ssl.enable", "mail.smtp.ssl.enable", "mail.debug")) {
            String value = legacyValue("spring.mail.properties." + key);
            if (value != null) {
                properties.put(key, value);
            }
        }
        Map<String, Object> map = defaultPlatformConfig(TYPE_MAIL);
        map.put("host", host == null ? "" : host);
        String port = legacyValue("spring.mail.port");
        map.put("port", port == null ? null : toNullablePort(port));
        map.put("username", username == null ? "" : username);
        map.put("password", password);
        map.put("from", username == null ? "" : username);
        map.put("protocol", defaultIfBlank(legacyValue("spring.mail.protocol"), "smtp"));
        map.put("defaultEncoding", defaultIfBlank(legacyValue("spring.mail.default-encoding"), "UTF-8"));
        map.put("timeJobSend", toBooleanValue(legacyValue("spring.mail.timeJobSend"), false));
        boolean sslEnable = toBooleanValue(properties.get("mail.smtp.ssl.enable"),
                toBooleanValue(properties.get("smtp.ssl.enable"), true));
        boolean smtpAuth = toBooleanValue(properties.get("mail.smtp.auth"), true);
        map.put("sslEnable", sslEnable);
        map.put("smtpAuth", smtpAuth);
        map.put("smtpTimeout", defaultIfBlank(legacyValue("spring.mail.properties.mail.smtp.timeout"), "10000"));
        map.put("debug", toBooleanValue(properties.get("mail.debug"), false));
        map.put("properties", properties);
        int status = password != null || (!smtpAuth && host != null) ? 1 : 0;
        saveImportedConfigSafely(platformInput(TYPE_MAIL, status, map), "邮件");
        log.info("已将外部遗留邮件配置导入 sys_third_app_config");
    }

    private void migrateLegacyLoginProviders() {
        String[] sources = {"GITHUB", "DINGTALK", "WECHAT_OPEN", "WECHAT_ENTERPRISE", "FEISHU"};
        for (String source : sources) {
            String thirdType = "login_" + source.toLowerCase(Locale.ROOT);
            if (findRow(thirdType) != null) {
                continue;
            }
            String prefix = "justauth.type." + source + ".";
            String clientId = legacyValue(prefix + "client-id");
            if (clientId == null) {
                continue;
            }
            String clientSecret = legacyValue(prefix + "client-secret");
            String redirectUri = legacyValue(prefix + "redirect-uri");
            if (redirectUri != null && redirectUri.startsWith("http://sso.test.com")) {
                redirectUri = null;
            }
            String agentId = legacyValue(prefix + "agent-id");
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("clientId", clientId);
            map.put("clientSecret", clientSecret);
            map.put("redirectUri", redirectUri == null ? "" : redirectUri);
            map.put("ignoreCheckState", toBooleanValue(legacyValue(prefix + "ignore-check-state"), false));
            boolean enterprise = LOGIN_ENTERPRISE_TYPES.contains(thirdType);
            if (enterprise) {
                map.put("agentId", agentId);
            }
            int status = clientSecret != null && (!enterprise || agentId != null) ? 1 : 0;
            saveImportedConfigSafely(platformInput(thirdType, status, map), "第三方登录-" + source);
            log.info("已将外部遗留第三方登录配置导入 sys_third_app_config，thirdType={}", thirdType);
        }
    }

    private void saveImportedConfigSafely(ThirdPlatformConfigVO input, String label) {
        try {
            savePlatformConfig(input);
        } catch (Exception firstError) {
            if (Integer.valueOf(1).equals(input.getStatus())) {
                input.setStatus(0);
                savePlatformConfig(input);
                log.warn("旧{}配置已导入但未满足启用条件，已按停用状态保存：{}", label, firstError.getMessage());
            } else {
                throw firstError;
            }
        }
    }

    private Map<String, String> legacyTemplateMap() {
        Map<String, String> map = new LinkedHashMap<>();
        for (String key : REQUIRED_SMS_TEMPLATE_KEYS) {
            String value = legacyValue("jeecg.oss.sms-template.templateCode." + key);
            if (value != null) {
                map.put(key, value);
            }
        }
        return map;
    }

    private boolean hasNonBlankValue(Map<String, String> map) {
        for (String value : map.values()) {
            if (StringUtils.isNotBlank(value)) {
                return true;
            }
        }
        return false;
    }

    private String legacyValue(String property) {
        String value = environment.getProperty(property);
        if (value == null || value.isBlank() || value.contains("??")) {
            return null;
        }
        return value;
    }

    private ThirdPlatformConfigVO platformInput(String type, int status, Map<String, Object> config) {
        ThirdPlatformConfigVO input = new ThirdPlatformConfigVO();
        input.setThirdType(type);
        input.setStatus(status);
        input.setConfig(config);
        return input;
    }

    private void applyOss(ResolvedConfig resolved) {
        if (resolved == null || !resolved.complete()) {
            OssBootUtil.clearConfig();
        } else {
            OssBootUtil.configure(resolved.endpoint(), resolved.accessKey(), resolved.secretKey(),
                    resolved.bucketName(), resolved.staticDomain());
        }
    }

    private void applyMinio(ResolvedConfig resolved) {
        if (resolved == null || !resolved.complete()) {
            MinioUtil.clearConfig();
        } else {
            MinioUtil.configure(resolved.endpoint(), resolved.accessKey(), resolved.secretKey(), resolved.bucketName());
        }
    }

    private void validatePlatformType(String type) {
        if (StringUtils.isBlank(type) || !TYPE_PATTERN.matcher(type).matches() || RESERVED_IM_TYPES.contains(type)) {
            throw new JeecgBootException("不支持通过平台通用接口配置的第三方类型：" + type);
        }
    }

    private String typeToSmsProvider(String type) {
        if (TYPE_ALIYUN_SMS.equals(type)) {
            return CommonConstant.SMS_SEND_TYPE_ALI_YUN;
        }
        if (TYPE_TENCENT_SMS.equals(type)) {
            return CommonConstant.SMS_SEND_TYPE_TENCENT;
        }
        return null;
    }

    private Map<String, Object> toPlainMap(SysThirdAppConfig row) {
        Map<String, Object> map = readRawMap(row);
        for (Map.Entry<String, Object> entry : map.entrySet()) {
            Object value = entry.getValue();
            if (SECRET_KEYS.contains(entry.getKey()) && value instanceof String text) {
                entry.setValue(cryptoUtil.decryptSecret(text));
            }
        }
        return map;
    }

    private Map<String, Object> readRawMap(SysThirdAppConfig row) {
        if (row == null || StringUtils.isBlank(row.getConfigJson())) {
            return new LinkedHashMap<>();
        }
        try {
            return new LinkedHashMap<>(OBJECT_MAPPER.readValue(row.getConfigJson(), MAP_TYPE));
        } catch (Exception e) {
            throw new JeecgBootException("扩展配置JSON解析失败：" + e.getMessage());
        }
    }

    private String writeJson(Map<String, Object> config) {
        try {
            return OBJECT_MAPPER.writeValueAsString(config);
        } catch (Exception e) {
            throw new JeecgBootException("扩展配置序列化失败：" + e.getMessage());
        }
    }

    private String normalizeOssEndpoint(String endpoint) {
        if (endpoint == null) {
            return null;
        }
        String value = endpoint;
        if (value.startsWith("http://")) {
            value = value.substring(7);
        } else if (value.startsWith("https://")) {
            value = value.substring(8);
        }
        return stripTrailingSlash(value);
    }

    private String normalizeMinioUrl(String url) {
        if (url == null) {
            return null;
        }
        String value = url;
        String lower = value.toLowerCase();
        if (!lower.startsWith("http://") && !lower.startsWith("https://")) {
            value = "http://" + value;
        }
        return stripTrailingSlash(value) + "/";
    }

    private String stripTrailingSlash(String value) {
        if (value == null) {
            return null;
        }
        String result = value;
        while (result.endsWith("/") && !result.isEmpty()) {
            result = result.substring(0, result.length() - 1);
        }
        return result.isEmpty() ? null : result;
    }

    @SuppressWarnings("unchecked")
    private Map<String, String> toStringMap(Object value) {
        Map<String, String> result = new LinkedHashMap<>();
        if (value instanceof Map<?, ?> source) {
            for (Map.Entry<?, ?> entry : source.entrySet()) {
                if (entry.getKey() != null) {
                    result.put(String.valueOf(entry.getKey()), entry.getValue() == null ? "" : String.valueOf(entry.getValue()));
                }
            }
        }
        return result;
    }

    private String str(Object value) {
        return value == null ? null : value.toString();
    }

    private boolean isInvalidCredential(Object value) {
        if (value == null) {
            return true;
        }
        String text = value.toString().trim();
        return text.isEmpty() || "??".equals(text);
    }

    private Integer toNullablePort(Object value) {
        if (value == null || value.toString().isBlank()) {
            return null;
        }
        try {
            int port = Integer.parseInt(value.toString().trim());
            if (port < 1 || port > 65535) {
                throw new IllegalArgumentException();
            }
            return port;
        } catch (NumberFormatException e) {
            throw new JeecgBootException("SMTP 端口号必须在 1~65535 之间");
        }
    }

    private boolean toBooleanValue(Object value, boolean defaultValue) {
        if (value == null) {
            return defaultValue;
        }
        if (value instanceof Boolean bool) {
            return bool;
        }
        return Boolean.parseBoolean(value.toString());
    }

    private String cleanString(Object value) {
        String text = str(value);
        return text == null ? null : text.trim();
    }

    private String defaultIfBlank(String value, String defaultValue) {
        return StringUtils.isBlank(value) ? defaultValue : value;
    }

    private record ResolvedConfig(String endpoint, String accessKey, String secretKey,
                                  String bucketName, String staticDomain) {
        boolean complete() {
            return StringUtils.isNoneBlank(endpoint, accessKey, secretKey, bucketName);
        }
    }
}
