package org.jeecg.config.mail;

import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.jeecg.common.exception.JeecgBootException;
import org.jeecg.config.platform.PlatformConfigHolder;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Properties;

@Slf4j
public final class MailSenderHolder {

    private static final long CACHE_TTL_MS = 5_000L;
    private static final Object CONFIG_LOCK = new Object();
    private static final Object SENDER_LOCK = new Object();

    private static volatile boolean configLoaded;
    private static volatile long configLoadedAt;
    private static volatile MailRuntimeConfig configSnapshot;
    private static volatile JavaMailSenderImpl senderImpl;
    private static volatile MailRuntimeConfig senderConfigSnapshot;

    private MailSenderHolder() {
    }

    public static MailRuntimeConfig getConfig() {
        long now = System.currentTimeMillis();
        if (configLoaded && now - configLoadedAt < CACHE_TTL_MS) {
            return configSnapshot;
        }
        synchronized (CONFIG_LOCK) {
            if (configLoaded && System.currentTimeMillis() - configLoadedAt < CACHE_TTL_MS) {
                return configSnapshot;
            }
            try {
                Map<String, Object> map = PlatformConfigHolder.getConfig("mail");
                configSnapshot = map == null ? null : fromMap(map);
            } catch (Exception e) {
                log.warn("加载邮件配置失败：{}", e.getMessage());
                if (!configLoaded) {
                    configSnapshot = null;
                }
            } finally {
                configLoaded = true;
                configLoadedAt = System.currentTimeMillis();
            }
            return configSnapshot;
        }
    }

    public static JavaMailSender getMailSender() {
        return getMailSender(getConfig());
    }

    public static JavaMailSender getMailSender(MailRuntimeConfig config) {
        if (config == null || StringUtils.isBlank(config.getHost())) {
            throw new JeecgBootException("邮件服务未配置或未启用，请在第三方配置页面维护并启用邮件配置");
        }
        synchronized (SENDER_LOCK) {
            if (senderImpl == null || !Objects.equals(senderConfigSnapshot, config)) {
                senderImpl = buildSender(config);
                senderConfigSnapshot = config;
            }
            return senderImpl;
        }
    }

    public static String getFromAddress() {
        return getFromAddress(getConfig());
    }

    public static String getFromAddress(MailRuntimeConfig config) {
        if (config == null) {
            throw new JeecgBootException("邮件服务未配置或未启用，请在第三方配置页面维护并启用邮件配置");
        }
        String from = StringUtils.isNotBlank(config.getFrom()) ? config.getFrom().trim()
                : StringUtils.trim(config.getUsername());
        if (StringUtils.isBlank(from)) {
            throw new JeecgBootException("邮件发件人地址未配置，请填写发件人 from 或邮箱账号 username");
        }
        return from;
    }

    public static boolean isTimeJobSendEnabled() {
        MailRuntimeConfig config = getConfig();
        return config != null && Boolean.TRUE.equals(config.getTimeJobSend());
    }

    public static void invalidateCache() {
        synchronized (CONFIG_LOCK) {
            configLoadedAt = 0;
        }
    }

    private static JavaMailSenderImpl buildSender(MailRuntimeConfig config) {
        JavaMailSenderImpl sender = new JavaMailSenderImpl();
        sender.setHost(config.getHost().trim());
        if (config.getPort() != null) {
            sender.setPort(config.getPort());
        } else if (config.getSslEnable() == null || config.getSslEnable()) {
            sender.setPort(465);
        }
        if (StringUtils.isNotBlank(config.getUsername())) {
            sender.setUsername(config.getUsername());
        }
        if (StringUtils.isNotBlank(config.getPassword())) {
            sender.setPassword(config.getPassword());
        }
        sender.setProtocol(StringUtils.defaultIfBlank(config.getProtocol(), "smtp"));
        sender.setDefaultEncoding(StringUtils.defaultIfBlank(config.getDefaultEncoding(), "UTF-8"));

        Properties properties = new Properties();
        if (config.getProperties() != null) {
            for (Map.Entry<String, String> entry : config.getProperties().entrySet()) {
                if (entry.getKey() != null && entry.getValue() != null) {
                    properties.setProperty(entry.getKey(), entry.getValue());
                }
            }
        }
        boolean auth = config.getSmtpAuth() == null || config.getSmtpAuth();
        boolean ssl = config.getSslEnable() == null || config.getSslEnable();
        properties.setProperty("mail.smtp.auth", String.valueOf(auth));
        properties.setProperty("mail.smtp.ssl.enable", String.valueOf(ssl));
        if (StringUtils.isNotBlank(config.getSmtpTimeout())) {
            String timeout = config.getSmtpTimeout().trim();
            properties.setProperty("mail.smtp.timeout", timeout);
            properties.setProperty("mail.smtp.connectiontimeout", timeout);
            properties.setProperty("mail.smtp.writetimeout", timeout);
        }
        properties.setProperty("mail.debug", String.valueOf(Boolean.TRUE.equals(config.getDebug())));
        sender.setJavaMailProperties(properties);
        return sender;
    }

    private static MailRuntimeConfig fromMap(Map<String, Object> map) {
        MailRuntimeConfig config = new MailRuntimeConfig();
        config.setHost(trimToNull(map.get("host")));
        config.setPort(toInteger(map.get("port")));
        config.setUsername(trimToNull(map.get("username")));
        config.setPassword(str(map.get("password")));
        config.setFrom(trimToNull(map.get("from")));
        config.setProtocol(StringUtils.defaultIfBlank(trimToNull(map.get("protocol")), "smtp"));
        config.setDefaultEncoding(StringUtils.defaultIfBlank(trimToNull(map.get("defaultEncoding")), "UTF-8"));
        config.setTimeJobSend(toBoolean(map.get("timeJobSend"), false));
        config.setSslEnable(toBoolean(map.get("sslEnable"), true));
        config.setSmtpAuth(toBoolean(map.get("smtpAuth"), true));
        config.setSmtpTimeout(StringUtils.defaultIfBlank(str(map.get("smtpTimeout")), "10000"));
        config.setDebug(toBoolean(map.get("debug"), false));
        Map<String, String> props = new LinkedHashMap<>();
        Object rawProps = map.get("properties");
        if (rawProps instanceof Map<?, ?> source) {
            for (Map.Entry<?, ?> entry : source.entrySet()) {
                if (entry.getKey() != null && entry.getValue() != null) {
                    props.put(String.valueOf(entry.getKey()), String.valueOf(entry.getValue()));
                }
            }
        }
        config.setProperties(props);
        return config;
    }

    private static Boolean toBoolean(Object value, boolean defaultValue) {
        if (value == null) {
            return defaultValue;
        }
        if (value instanceof Boolean bool) {
            return bool;
        }
        return Boolean.parseBoolean(value.toString());
    }

    private static Integer toInteger(Object value) {
        if (value == null || value.toString().isBlank()) {
            return null;
        }
        if (value instanceof Number number) {
            return number.intValue();
        }
        return Integer.valueOf(value.toString().trim());
    }

    private static String trimToNull(Object value) {
        String text = str(value);
        return StringUtils.isBlank(text) ? null : text.trim();
    }

    private static String str(Object value) {
        return value == null ? null : value.toString();
    }
}
