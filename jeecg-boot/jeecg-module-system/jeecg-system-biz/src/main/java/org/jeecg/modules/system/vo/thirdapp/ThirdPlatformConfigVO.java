package org.jeecg.modules.system.vo.thirdapp;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;
import java.util.Map;

@Data
@Schema(description = "平台级第三方扩展配置")
public class ThirdPlatformConfigVO implements Serializable {
    private static final long serialVersionUID = 1L;

    private String id;
    private String thirdType;
    private Integer tenantId;
    private Integer status;

    @Schema(description = "扩展配置参数，敏感字段返回空字符串")
    private Map<String, Object> config;

    @Schema(description = "敏感字段是否已配置")
    private Map<String, Boolean> secretConfigured;
}
