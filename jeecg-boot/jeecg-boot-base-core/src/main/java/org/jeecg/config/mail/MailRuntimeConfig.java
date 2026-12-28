package org.jeecg.config.mail;

import lombok.Data;

import java.io.Serializable;
import java.util.Map;

@Data
public class MailRuntimeConfig implements Serializable {
    private static final long serialVersionUID = 1L;

    private String host;
    private Integer port;
    private String username;
    private String password;
    private String from;
    private String protocol;
    private String defaultEncoding;
    private Boolean timeJobSend;
    private Boolean sslEnable;
    private Boolean smtpAuth;
    private String smtpTimeout;
    private Boolean debug;
    private Map<String, String> properties;
}
