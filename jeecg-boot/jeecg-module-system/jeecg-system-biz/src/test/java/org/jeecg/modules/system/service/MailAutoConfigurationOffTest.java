package org.jeecg.modules.system.service;

import org.jeecg.common.exception.JeecgBootException;
import org.jeecg.config.mail.MailSenderHolder;
import org.jeecg.config.platform.PlatformConfigHolder;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.mail.autoconfigure.MailSenderAutoConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.*;

class MailAutoConfigurationOffTest {

    @AfterEach
    void tearDown() {
        ReflectionTestUtils.setField(PlatformConfigHolder.class, "provider", null);
        MailSenderHolder.invalidateCache();
    }

    @Test
    void bootMailAutoConfigurationBacksOffWithoutHostAndHolderFailsClearly() {
        new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(MailSenderAutoConfiguration.class))
                .run(context -> {
                    assertFalse(context.containsBean("mailSender"));
                    assertTrue(context.getBeansOfType(JavaMailSender.class).isEmpty());
                });

        new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(MailSenderAutoConfiguration.class))
                .withPropertyValues("spring.mail.host=smtp.example.com")
                .run(context -> assertTrue(context.containsBean("mailSender")));

        ReflectionTestUtils.setField(PlatformConfigHolder.class, "provider", null);
        MailSenderHolder.invalidateCache();
        assertThrows(JeecgBootException.class, MailSenderHolder::getMailSender);
    }
}
