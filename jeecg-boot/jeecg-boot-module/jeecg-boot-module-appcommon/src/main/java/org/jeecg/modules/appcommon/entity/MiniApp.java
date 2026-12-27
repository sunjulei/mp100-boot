package org.jeecg.modules.appcommon.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.springframework.format.annotation.DateTimeFormat;

import java.io.Serializable;
import java.util.Date;

@Data
@TableName("admin_mini_app")
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = false)
@Schema(description = "小程序管控档案")
public class MiniApp implements Serializable {
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    @Schema(description = "主键")
    private String id;

    @Schema(description = "小程序唯一编码（app001），自动生成不可修改")
    private String appCode;

    @Schema(description = "小程序名称")
    private String appName;

    @Schema(description = "小程序Logo")
    private String appLogo;

    @Schema(description = "微信原始ID（gh_xxx）")
    private String wechatOriginalId;

    @Schema(description = "微信小程序AppID")
    private String wechatAppid;

    @Schema(description = "微信小程序AppSecret（AES加密存储，返回时脱敏）")
    private String wechatSecret;

    @Schema(description = "排序号")
    private Integer sortNo;

    @Schema(description = "总开关：1启用 0停用")
    private String status;

    @Schema(description = "微信登录开关：1启用 0停用")
    private String wxLoginEnabled;

    @Schema(description = "账号密码登录开关：1启用 0停用")
    private String pwdLoginEnabled;

    @Schema(description = "Token有效期（秒），为空默认7天")
    private Integer tokenTtl;

    @Schema(description = "备注")
    private String remark;

    @Schema(description = "创建人")
    private String createBy;

    @JsonFormat(timezone = "GMT+8", pattern = "yyyy-MM-dd HH:mm:ss")
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @Schema(description = "创建时间")
    private Date createTime;

    @Schema(description = "修改人")
    private String updateBy;

    @JsonFormat(timezone = "GMT+8", pattern = "yyyy-MM-dd HH:mm:ss")
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @Schema(description = "修改时间")
    private Date updateTime;

    @TableLogic
    @Schema(description = "删除标志：0正常 1已删除")
    private Integer delFlag;
}
