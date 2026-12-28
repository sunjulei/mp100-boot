package org.jeecg.modules.system.service;

import com.alibaba.fastjson.JSONObject;
import com.aliyun.oss.OSSClient;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.jeecg.common.constant.enums.DySmsEnum;
import org.jeecg.common.exception.JeecgBootBizTipException;
import org.jeecg.common.exception.JeecgBootException;
import org.jeecg.common.util.ConfigCryptoUtil;
import org.jeecg.common.util.MinioUtil;
import org.jeecg.common.util.TencentSms;
import org.jeecg.common.util.oss.OssBootUtil;
import org.jeecg.config.mail.MailSenderHolder;
import org.jeecg.config.platform.PlatformConfigHolder;
import org.jeecg.modules.jmreport.config.JmReportBaseConfig;
import org.jeecg.modules.system.util.ThirdPartyLoginSupport;
import me.zhyd.oauth.cache.AuthStateCache;
import me.zhyd.oauth.request.AuthRequest;
import org.jeecg.config.sms.SmsRuntimeConfig;
import org.jeecg.modules.system.controller.ThirdAppController;
import org.jeecg.modules.system.entity.SysThirdAppConfig;
import org.jeecg.modules.system.service.impl.SysThirdAppConfigServiceImpl;
import org.jeecg.modules.system.vo.thirdapp.ThirdPlatformConfigVO;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class SysThirdAppConfigServiceImplTest {

    private final ConfigCryptoUtil cryptoUtil = new ConfigCryptoUtil("third-config-unit-test-key");
    private final Map<String, SysThirdAppConfig> store = new LinkedHashMap<>();
    private InMemoryThirdConfigService service;
    private JmReportBaseConfig jmReportBaseConfig;

    @BeforeEach
    void setUp() {
        service = newService(store);
        jmReportBaseConfig = new JmReportBaseConfig();
        ReflectionTestUtils.setField(service, "jmReportBaseConfig", jmReportBaseConfig);
        MailSenderHolder.invalidateCache();
    }

    @AfterEach
    void tearDown() {
        ReflectionTestUtils.setField(PlatformConfigHolder.class, "provider", null);
        MailSenderHolder.invalidateCache();
        OssBootUtil.clearConfig();
        MinioUtil.clearConfig();
    }

    @Test
    void ossConfigIsEncryptedMaskedHotReloadedAndSupportsRestartLoad() {
        Map<String, Object> config = new LinkedHashMap<>();
        config.put("endpoint", "https://oss-cn-hangzhou.aliyuncs.com/");
        config.put("accessKey", "oss-ak");
        config.put("secretKey", "oss-plain-secret");
        config.put("bucketName", "bucket-one");
        config.put("staticDomain", "https://cdn.example.com/");
        service.savePlatformConfig(platformInput("oss", 1, config));

        SysThirdAppConfig storedRow = store.get("oss");
        assertNotNull(storedRow.getConfigJson());
        assertFalse(storedRow.getConfigJson().contains("oss-plain-secret"));
        assertTrue(storedRow.getConfigJson().contains("ENC:"));

        ThirdPlatformConfigVO view = service.getPlatformConfig("oss");
        assertEquals("", view.getConfig().get("secretKey"));
        assertEquals(Boolean.TRUE, view.getSecretConfigured().get("secretKey"));
        assertEquals("https://cdn.example.com", view.getConfig().get("staticDomain"));
        assertEquals("oss-plain-secret", viewSecret("oss", "secretKey"));

        assertEquals("oss-cn-hangzhou.aliyuncs.com", OssBootUtil.getEndPoint());
        assertEquals("bucket-one", OssBootUtil.getBucketName());
        OSSClient firstClient = OssBootUtil.getOssClient();
        assertEquals("https", firstClient.getEndpoint().getScheme());

        config.put("endpoint", "oss-cn-shanghai.aliyuncs.com");
        config.put("secretKey", "");
        service.savePlatformConfig(platformInput("oss", 1, config));
        assertEquals("oss-plain-secret", viewSecret("oss", "secretKey"));
        OSSClient secondClient = OssBootUtil.getOssClient();
        assertNotSame(firstClient, secondClient);

        service.savePlatformConfig(platformInput("oss", 0, config));
        assertNull(OssBootUtil.getEndPoint());

        service.savePlatformConfig(platformInput("oss", 1, config));
        OssBootUtil.clearConfig();
        InMemoryThirdConfigService restarted = newService(store);
        restarted.ensureOssConfig();
        assertEquals("oss-cn-shanghai.aliyuncs.com", OssBootUtil.getEndPoint());
        assertEquals("oss-plain-secret", restarted.readStoredPlainForTest("oss", "secretKey"));
    }

    @Test
    void minioAndFutureGenericConfigShareJsonStorage() {
        Map<String, Object> minio = new LinkedHashMap<>();
        minio.put("endpoint", "127.0.0.1:9000");
        minio.put("accessKey", "minio-user");
        minio.put("secretKey", "minio-password");
        minio.put("bucketName", "minio-bucket");
        service.savePlatformConfig(platformInput("minio", 1, minio));
        assertEquals("http://127.0.0.1:9000/", MinioUtil.getMinioUrl());
        assertEquals("minio-bucket", MinioUtil.getBucketName());

        Map<String, Object> futureConfig = new LinkedHashMap<>();
        futureConfig.put("appId", "future-app");
        futureConfig.put("clientSecret", "future-secret");
        service.savePlatformConfig(platformInput("custom_push", 1, futureConfig));

        ThirdPlatformConfigVO futureView = service.getPlatformConfig("custom_push");
        assertEquals("future-app", futureView.getConfig().get("appId"));
        assertEquals("", futureView.getConfig().get("clientSecret"));
        assertEquals(Boolean.TRUE, futureView.getSecretConfigured().get("clientSecret"));
        assertFalse(store.get("custom_push").getConfigJson().contains("future-secret"));
        assertEquals(0, store.get("custom_push").getTenantId());

        assertThrows(JeecgBootException.class, () -> service.getPlatformConfig("dingtalk"));
        assertThrows(JeecgBootException.class, () -> service.savePlatformConfig(platformInput("feishu", 1, futureConfig)));
    }

    @Test
    void smsChannelsSwitchExclusivelyAndAliyunCanFallbackOrClearOverride() {
        Map<String, Object> oss = new LinkedHashMap<>();
        oss.put("endpoint", "oss-cn-beijing.aliyuncs.com");
        oss.put("accessKey", "shared-oss-ak");
        oss.put("secretKey", "shared-oss-sk");
        oss.put("bucketName", "oss-bucket");
        service.savePlatformConfig(platformInput("oss", 1, oss));

        Map<String, Object> ali = baseAliyunSmsConfig();
        service.savePlatformConfig(platformInput("aliyun_sms", 1, ali));
        SmsRuntimeConfig aliRuntime = service.getSmsConfig();
        assertEquals(SmsRuntimeConfig.TYPE_ALIYUN, aliRuntime.getSendType());
        assertEquals("shared-oss-ak", aliRuntime.getAccessKeyId());
        assertEquals("shared-oss-sk", aliRuntime.getAccessKeySecret());

        Map<String, Object> tencent = new LinkedHashMap<>();
        tencent.put("secretId", "tx-secret-id");
        tencent.put("secretKey", "tx-secret-key");
        tencent.put("sdkAppId", "1300000000");
        tencent.put("signature", "腾讯云签名");
        tencent.put("region", "ap-beijing");
        tencent.put("endpoint", "sms.tencentcloudapi.com");
        Map<String, String> tencentTemplates = new LinkedHashMap<>();
        tencentTemplates.put("SMS_175435174", "1001");
        tencentTemplates.put("SMS_465391221", "1002");
        tencentTemplates.put("SMS_175430166", "1003");
        tencent.put("templateCode", tencentTemplates);
        service.savePlatformConfig(platformInput("tencent_sms", 1, tencent));

        assertEquals(Integer.valueOf(0), store.get("aliyun_sms").getStatus());
        SmsRuntimeConfig txRuntime = service.getSmsConfig();
        assertEquals(SmsRuntimeConfig.TYPE_TENCENT, txRuntime.getSendType());
        assertEquals("tx-secret-key", txRuntime.getSecretKey());
        assertEquals("腾讯云签名", txRuntime.getSignature());

        SmsRuntimeConfig txNoSign = new SmsRuntimeConfig();
        txNoSign.setSignature("");
        txNoSign.setTemplateCode(Map.of("SMS_175435174", "9999"));
        com.tencentcloudapi.sms.v20210111.models.SendSmsRequest req = ReflectionTestUtils.invokeMethod(
                TencentSms.class, "buildSendSmsRequest", "13800138000", new JSONObject(), DySmsEnum.LOGIN_TEMPLATE_CODE, txNoSign);
        assertNotNull(req);
        assertEquals("9999", req.getTemplateId());

        ali.put("accessKeyId", "sms-own-ak");
        ali.put("accessKeySecret", "sms-own-sk");
        service.savePlatformConfig(platformInput("aliyun_sms", 1, ali));
        assertEquals(Integer.valueOf(0), store.get("tencent_sms").getStatus());
        SmsRuntimeConfig ownAkRuntime = service.getSmsConfig();
        assertEquals(SmsRuntimeConfig.TYPE_ALIYUN, ownAkRuntime.getSendType());
        assertEquals("sms-own-ak", ownAkRuntime.getAccessKeyId());
        assertEquals("sms-own-sk", ownAkRuntime.getAccessKeySecret());

        ali.put("accessKeyId", "");
        ali.put("accessKeySecret", "");
        service.savePlatformConfig(platformInput("aliyun_sms", 1, ali));
        SmsRuntimeConfig fallbackAgain = service.getSmsConfig();
        assertEquals("shared-oss-ak", fallbackAgain.getAccessKeyId());
        assertEquals("shared-oss-sk", fallbackAgain.getAccessKeySecret());
    }

    @Test
    void legacyExternalEnvironmentImportsOnceAndSkipsPlaceholders() {
        MockEnvironment env = new MockEnvironment()
                .withProperty("jeecg.oss.endpoint", "oss-cn-qingdao.aliyuncs.com")
                .withProperty("jeecg.oss.accessKey", "legacy-ak")
                .withProperty("jeecg.oss.secretKey", "legacy-sk")
                .withProperty("jeecg.oss.bucketName", "legacy-bucket")
                .withProperty("jeecg.smsSendType", "tencent")
                .withProperty("jeecg.oss.sms-template.signature", "外部签名")
                .withProperty("jeecg.oss.sms-template.templateCode.SMS_175435174", "tx-1001")
                .withProperty("jeecg.oss.sms-template.templateCode.SMS_465391221", "tx-1002")
                .withProperty("jeecg.oss.sms-template.templateCode.SMS_175430166", "tx-1003")
                .withProperty("jeecg.tencent.secretId", "legacy-tx-id")
                .withProperty("jeecg.tencent.secretKey", "legacy-tx-key")
                .withProperty("jeecg.tencent.sdkAppId", "1400000000");
        service.setEnvironmentForTest(env);
        service.runLegacyMigration();

        assertNotNull(store.get("oss"));
        assertEquals(Integer.valueOf(0), store.get("aliyun_sms").getStatus());
        assertEquals(Integer.valueOf(1), store.get("tencent_sms").getStatus());
        assertEquals("外部签名", storeValue("tencent_sms", "signature"));
        assertEquals("tx-1001", service.getSmsConfig().getTemplateCode().get("SMS_175435174"));

        env.setProperty("jeecg.oss.accessKey", "changed-ak");
        service.runLegacyMigration();
        assertEquals("legacy-ak", storeValue("oss", "accessKey"));

        Map<String, SysThirdAppConfig> placeholderStore = new LinkedHashMap<>();
        InMemoryThirdConfigService placeholderService = newService(placeholderStore);
        MockEnvironment placeholderEnv = new MockEnvironment()
                .withProperty("jeecg.oss.endpoint", "oss-cn-beijing.aliyuncs.com")
                .withProperty("jeecg.oss.accessKey", "??")
                .withProperty("jeecg.oss.secretKey", "??");
        placeholderService.setEnvironmentForTest(placeholderEnv);
        placeholderService.runLegacyMigration();
        assertTrue(placeholderStore.isEmpty());
    }

    @Test
    void encPrefixSecretIsEncryptedAndLegacyControllerRejectsPlatformTypes() {
        Map<String, Object> minio = new LinkedHashMap<>();
        minio.put("endpoint", "http://127.0.0.1:9000");
        minio.put("accessKey", "minio-user");
        minio.put("secretKey", "ENC:literal-secret-prefix");
        minio.put("bucketName", "files");
        service.savePlatformConfig(platformInput("minio", 1, minio));
        assertFalse(store.get("minio").getConfigJson().contains("literal-secret-prefix"));
        assertEquals("ENC:literal-secret-prefix", viewSecret("minio", "secretKey"));

        ThirdAppController controller = new ThirdAppController();
        assertThrows(JeecgBootBizTipException.class, () -> controller.getThirdAppByTenantId(0, "oss"));
        SysThirdAppConfig input = new SysThirdAppConfig();
        input.setThirdType("tencent_sms");
        assertThrows(JeecgBootBizTipException.class, () -> controller.addThirdAppConfig(input));
    }

    private String storeValue(String type, String key) {
        try {
            Map<String, Object> map = new com.fasterxml.jackson.databind.ObjectMapper()
                    .readValue(store.get(type).getConfigJson(), Map.class);
            Object value = map.get(key);
            if (value instanceof String text && text.startsWith(ConfigCryptoUtil.ENCRYPTED_PREFIX)) {
                return cryptoUtil.decryptSecret(text);
            }
            return value == null ? null : value.toString();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    @Test
    void baiduGaodeAndMailConfigsEncryptValidateAndHotApply() throws Exception {
        Map<String, Object> baidu = new LinkedHashMap<>();
        baidu.put("appId", "b-app");
        baidu.put("apiKey", "b-key");
        baidu.put("secretKey", "b-secret");
        service.savePlatformConfig(platformInput("baidu_api", 1, baidu));
        assertEquals("b-secret", service.getEnabledConfig("baidu_api").get("secretKey"));
        assertEquals("", service.getPlatformConfig("baidu_api").getConfig().get("secretKey"));
        assertFalse(store.get("baidu_api").getConfigJson().contains("b-secret"));
        service.savePlatformConfig(platformInput("baidu_api", 0, baidu));
        assertNull(service.getEnabledConfig("baidu_api"));

        Map<String, Object> gaode = new LinkedHashMap<>();
        gaode.put("apiKey", "gaode-key");
        gaode.put("secretKey", "gaode-sec");
        service.savePlatformConfig(platformInput("gaode_map", 1, gaode));
        assertNotNull(jmReportBaseConfig.getGaoDeApi());
        String serializedGaode = new com.fasterxml.jackson.databind.ObjectMapper()
                .writeValueAsString(jmReportBaseConfig.getGaoDeApi());
        assertTrue(serializedGaode.contains("\"apiKey\":\"gaode-key\""));
        assertTrue(serializedGaode.contains("\"apiSecret\":\"gaode-sec\""));
        service.savePlatformConfig(platformInput("gaode_map", 0, gaode));
        assertNull(jmReportBaseConfig.getGaoDeApi());

        Map<String, Object> mail = new LinkedHashMap<>();
        mail.put("host", "smtp.example.com");
        mail.put("port", 465);
        mail.put("username", "user@example.com");
        mail.put("password", "mail-auth-code");
        mail.put("from", "noreply@example.com");
        mail.put("timeJobSend", true);
        service.savePlatformConfig(platformInput("mail", 1, mail));

        ReflectionTestUtils.setField(PlatformConfigHolder.class, "provider", service);
        JavaMailSenderImpl mailSender = (JavaMailSenderImpl) MailSenderHolder.getMailSender();
        assertEquals("smtp.example.com", mailSender.getHost());
        assertEquals(465, mailSender.getPort());
        assertEquals("user@example.com", mailSender.getUsername());
        assertEquals("mail-auth-code", mailSender.getPassword());
        assertEquals("true", mailSender.getJavaMailProperties().getProperty("mail.smtp.ssl.enable"));
        assertEquals("noreply@example.com", MailSenderHolder.getFromAddress());
        assertTrue(MailSenderHolder.isTimeJobSendEnabled());

        Map<String, Object> viewMail = service.getPlatformConfig("mail").getConfig();
        assertEquals("", viewMail.get("password"));
        assertFalse(store.get("mail").getConfigJson().contains("mail-auth-code"));

        mail.put("properties", Map.of("mail.smtp.password", "leak-attempt"));
        Map<String, Object> unsafeMail = mail;
        assertThrows(JeecgBootException.class, () -> service.savePlatformConfig(platformInput("mail", 1, unsafeMail)));
    }

    @Test
    void loginConfigsBuildDynamicAuthRequestsAndValidateEnterpriseAgentId() {
        Map<String, Object> github = new LinkedHashMap<>();
        github.put("clientId", "gh-client");
        github.put("clientSecret", "gh-secret");
        github.put("redirectUri", "");
        service.savePlatformConfig(platformInput("login_github", 1, github));

        Map<String, Object> plain = service.getEnabledConfig("login_github");
        assertNotNull(plain);
        assertEquals("gh-secret", plain.get("clientSecret"));
        String redirect = ThirdPartyLoginSupport.resolveRedirectUri(plain, "github", "http://127.0.0.1:8080/jeecg-boot/");
        assertEquals("http://127.0.0.1:8080/jeecg-boot/sys/thirdLogin/github/callback", redirect);
        AuthRequest request = ThirdPartyLoginSupport.buildAuthRequest("github", plain, redirect, new MemoryAuthStateCache());
        String authorizeUrl = request.authorize("state-123");
        assertNotNull(authorizeUrl);
        assertTrue(authorizeUrl.contains("gh-client"));
        assertFalse(store.get("login_github").getConfigJson().contains("gh-secret"));

        assertEquals("AuthDingTalkRequest", ThirdPartyLoginSupport.buildAuthRequest("dingtalk",
                Map.of("clientId", "dt-id", "clientSecret", "dt-secret"), "https://example.com/dt", new MemoryAuthStateCache()).getClass().getSimpleName());
        assertEquals("AuthWeChatOpenRequest", ThirdPartyLoginSupport.buildAuthRequest("wechat_open",
                Map.of("clientId", "wx-id", "clientSecret", "wx-secret"), "https://example.com/wx", new MemoryAuthStateCache()).getClass().getSimpleName());

        Map<String, Object> enterprise = new LinkedHashMap<>();
        enterprise.put("clientId", "corp-id");
        enterprise.put("clientSecret", "corp-secret");
        assertThrows(JeecgBootException.class,
                () -> service.savePlatformConfig(platformInput("login_wechat_enterprise", 1, enterprise)));
        enterprise.put("agentId", "1000002");
        service.savePlatformConfig(platformInput("login_wechat_enterprise", 1, enterprise));
        Map<String, Object> enterprisePlain = service.getEnabledConfig("login_wechat_enterprise");
        assertEquals("AuthWeChatEnterpriseQrcodeRequest", ThirdPartyLoginSupport.buildAuthRequest("wechat_enterprise", enterprisePlain,
                "https://example.com/callback", new MemoryAuthStateCache()).getClass().getSimpleName());

        service.savePlatformConfig(platformInput("login_github", 0, github));
        assertNull(service.getEnabledConfig("login_github"));
    }

    @Test
    void legacyBaiduGaodeMailAndLoginEnvironmentImport() {
        MockEnvironment env = new MockEnvironment()
                .withProperty("jeecg.baidu-api.app-id", "baidu-app")
                .withProperty("jeecg.baidu-api.api-key", "baidu-key")
                .withProperty("jeecg.baidu-api.secret-key", "baidu-secret")
                .withProperty("jeecg.jmreport.gao-de-api.api-key", "legacy-gaode-key")
                .withProperty("jeecg.jmreport.gao-de-api.secret-key", "legacy-gaode-sec")
                .withProperty("spring.mail.host", "smtp.163.com")
                .withProperty("spring.mail.username", "sender@163.com")
                .withProperty("spring.mail.password", "mail-pass")
                .withProperty("spring.mail.timeJobSend", "true")
                .withProperty("justauth.type.GITHUB.client-id", "gh-ext-id")
                .withProperty("justauth.type.GITHUB.client-secret", "gh-ext-secret")
                .withProperty("justauth.type.GITHUB.redirect-uri", "http://sso.test.com:8080/jeecg-boot/sys/thirdLogin/github/callback");
        service.setEnvironmentForTest(env);
        service.runLegacyMigration();

        assertEquals("baidu-secret", storeValue("baidu_api", "secretKey"));
        assertEquals("legacy-gaode-sec", storeValue("gaode_map", "secretKey"));
        assertEquals("legacy-gaode-sec", jmReportBaseConfig.getGaoDeApi().getSecretKey());
        assertEquals(Boolean.TRUE, storeValueBool("mail", "timeJobSend"));
        assertEquals(Integer.valueOf(1), store.get("login_github").getStatus());
        assertEquals("", storeValue("login_github", "redirectUri"));
        assertEquals("gh-ext-secret", storeValue("login_github", "clientSecret"));
    }

    private Boolean storeValueBool(String type, String key) {
        try {
            Map<String, Object> map = new com.fasterxml.jackson.databind.ObjectMapper()
                    .readValue(store.get(type).getConfigJson(), Map.class);
            return Boolean.valueOf(String.valueOf(map.get(key)));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    @Test
    void aiConfigsValidateEncryptPublishEventsAndImportExternalValues() {
        List<Object> published = new ArrayList<>();
        ReflectionTestUtils.setField(service, "eventPublisher", (org.springframework.context.ApplicationEventPublisher) published::add);

        Map<String, Object> chat = new LinkedHashMap<>();
        chat.put("provider", "OPENAI");
        chat.put("apiHost", "https://api.deepseek.com/v1");
        chat.put("model", "deepseek-v4-pro");
        chat.put("secretKey", "sk-live-ai-key");
        chat.put("timeout", 80);
        service.savePlatformConfig(platformInput("ai_default_chat", 1, chat));

        assertFalse(store.get("ai_default_chat").getConfigJson().contains("sk-live-ai-key"));
        assertEquals("sk-live-ai-key", service.getEnabledConfig("ai_default_chat").get("secretKey"));
        assertEquals("", service.getPlatformConfig("ai_default_chat").getConfig().get("secretKey"));
        assertFalse(published.isEmpty());

        Map<String, Object> badVoice = new LinkedHashMap<>(chat);
        badVoice.put("speed", 9.0);
        assertThrows(JeecgBootException.class,
                () -> service.savePlatformConfig(platformInput("ai_model_voice", 1, badVoice)));

        Map<String, Object> badBrave = new LinkedHashMap<>();
        badBrave.put("endpoint", "https://api.search.brave.com/res/v1/web/search");
        badBrave.put("secretKey", "brave-key");
        badBrave.put("count", 25);
        assertThrows(JeecgBootException.class,
                () -> service.savePlatformConfig(platformInput("brave_search", 1, badBrave)));

        Map<String, Object> pg = new LinkedHashMap<>();
        pg.put("host", "127.0.0.1");
        pg.put("database", "postgres");
        pg.put("user", "postgres");
        pg.put("table", "bad table;");
        pg.put("password", "pg-secret");
        assertThrows(JeecgBootException.class,
                () -> service.savePlatformConfig(platformInput("pgvector_store", 1, pg)));

        Map<String, SysThirdAppConfig> importStore = new LinkedHashMap<>();
        InMemoryThirdConfigService importService = newService(importStore);
        MockEnvironment env = new MockEnvironment()
                .withProperty("jeecg.ai-chat.apiKey", "sk-??")
                .withProperty("jeecg.ai-rag.brave-search.api-key", "??");
        importService.setEnvironmentForTest(env);
        importService.runLegacyMigration();
        assertFalse(importStore.containsKey("ai_default_chat"));
        assertFalse(importStore.containsKey("brave_search"));

        MockEnvironment realEnv = new MockEnvironment()
                .withProperty("jeecg.ai-chat.apiKey", "external-ai-key")
                .withProperty("jeecg.ai-chat.model", "deepseek-v4-flash")
                .withProperty("jeecg.ai-chat.apiHost", "https://api.deepseek.com/v1");
        importService.setEnvironmentForTest(realEnv);
        importService.runLegacyMigration();
        assertEquals("external-ai-key", importService.getEnabledConfig("ai_default_chat").get("secretKey"));
    }

    private Map<String, Object> baseAliyunSmsConfig() {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("accessKeyId", "");
        map.put("accessKeySecret", "");
        map.put("signature", "测试签名");
        map.put("region", "cn-hangzhou");
        map.put("endpoint", "dysmsapi.aliyuncs.com");
        map.put("templateCode", Map.of("SMS_175435174", "SMS_CUSTOM_LOGIN"));
        return map;
    }

    private ThirdPlatformConfigVO platformInput(String type, int status, Map<String, Object> config) {
        ThirdPlatformConfigVO vo = new ThirdPlatformConfigVO();
        vo.setThirdType(type);
        vo.setStatus(status);
        vo.setConfig(config);
        return vo;
    }

    private String viewSecret(String type, String key) {
        assertNotNull(store.get(type));
        return service.readStoredPlainForTest(type, key);
    }

    private InMemoryThirdConfigService newService(Map<String, SysThirdAppConfig> sharedStore) {
        InMemoryThirdConfigService result = new InMemoryThirdConfigService(sharedStore);
        ReflectionTestUtils.setField(result, "cryptoUtil", cryptoUtil);
        return result;
    }

    private static class MemoryAuthStateCache implements AuthStateCache {
        private final Map<String, String> values = new LinkedHashMap<>();

        @Override
        public void cache(String key, String value) {
            values.put(key, value);
        }

        @Override
        public void cache(String key, String value, long timeout) {
            values.put(key, value);
        }

        @Override
        public String get(String key) {
            return values.get(key);
        }

        @Override
        public boolean containsKey(String key) {
            return values.containsKey(key);
        }
    }

    private static class InMemoryThirdConfigService extends SysThirdAppConfigServiceImpl {
        private final Map<String, SysThirdAppConfig> sharedStore;

        InMemoryThirdConfigService(Map<String, SysThirdAppConfig> sharedStore) {
            this.sharedStore = sharedStore;
        }

        @Override
        protected List<SysThirdAppConfig> queryRows(Integer tenantId, String thirdType, Integer status) {
            SysThirdAppConfig row = sharedStore.get(thirdType);
            List<SysThirdAppConfig> result = new ArrayList<>();
            if (row != null && tenantId.equals(row.getTenantId()) && (status == null || status.equals(row.getStatus()))) {
                result.add(row);
            }
            return result;
        }

        @Override
        protected void insertRow(SysThirdAppConfig row) {
            if (row.getId() == null) {
                row.setId("test-" + row.getThirdType());
            }
            sharedStore.put(row.getThirdType(), row);
        }

        @Override
        protected void updateRow(SysThirdAppConfig row) {
            sharedStore.put(row.getThirdType(), row);
        }

        void setEnvironmentForTest(MockEnvironment environment) {
            ReflectionTestUtils.setField(this, "environment", environment);
        }

        void runLegacyMigration() {
            migrateLegacyEnvironmentConfigs();
        }

        String readStoredPlainForTest(String type, String key) {
            SysThirdAppConfig row = findRow(type);
            if (row == null) {
                return null;
            }
            Map<String, Object> map = ReflectionTestUtils.invokeMethod(this, "toPlainMap", row);
            return map != null && map.get(key) != null ? map.get(key).toString() : null;
        }
    }
}
