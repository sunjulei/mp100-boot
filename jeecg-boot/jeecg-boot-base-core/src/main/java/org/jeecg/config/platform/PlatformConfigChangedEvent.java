package org.jeecg.config.platform;

import org.springframework.context.ApplicationEvent;

public class PlatformConfigChangedEvent extends ApplicationEvent {

    private final String thirdType;

    public PlatformConfigChangedEvent(Object source, String thirdType) {
        super(source);
        this.thirdType = thirdType;
    }

    public String getThirdType() {
        return thirdType;
    }
}
