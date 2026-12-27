package org.jeecg.modules.appcommon.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.apache.shiro.authz.annotation.RequiresPermissions;
import org.jeecg.common.api.vo.Result;
import org.jeecg.common.aspect.annotation.AutoLog;
import org.jeecg.common.util.oConvertUtils;
import org.jeecg.modules.appcommon.entity.MiniApp;
import org.jeecg.modules.appcommon.service.IMiniAppService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

@Tag(name = "小程序管控")
@RestController
@RequestMapping("/miniApp/manage")
@Slf4j
public class MiniAppManageController {

    @Autowired
    private IMiniAppService miniAppService;

    @Operation(summary = "小程序档案-分页列表")
    @GetMapping("/list")
    @RequiresPermissions("miniApp:manage:list")
    public Result<IPage<MiniApp>> queryPageList(MiniApp miniApp,
                                               @RequestParam(name = "pageNo", defaultValue = "1") Integer pageNo,
                                               @RequestParam(name = "pageSize", defaultValue = "10") Integer pageSize) {
        LambdaQueryWrapper<MiniApp> wrapper = new LambdaQueryWrapper<>();
        if (miniApp != null) {
            if (oConvertUtils.isNotEmpty(miniApp.getAppCode())) {
                wrapper.like(MiniApp::getAppCode, miniApp.getAppCode().trim());
            }
            if (oConvertUtils.isNotEmpty(miniApp.getAppName())) {
                wrapper.like(MiniApp::getAppName, miniApp.getAppName().trim());
            }
            if (oConvertUtils.isNotEmpty(miniApp.getWechatAppid())) {
                wrapper.like(MiniApp::getWechatAppid, miniApp.getWechatAppid().trim());
            }
            if (oConvertUtils.isNotEmpty(miniApp.getStatus())) {
                wrapper.eq(MiniApp::getStatus, miniApp.getStatus());
            }
        }
        wrapper.orderByAsc(MiniApp::getSortNo).orderByAsc(MiniApp::getCreateTime);
        Page<MiniApp> page = new Page<>(pageNo, pageSize);
        IPage<MiniApp> result = miniAppService.page(page, wrapper);
        result.getRecords().forEach(miniAppService::maskSecret);
        return Result.OK(result);
    }

    @AutoLog(value = "小程序管控-新增")
    @Operation(summary = "小程序档案-新增")
    @RequiresPermissions("miniApp:manage:add")
    @PostMapping("/add")
    public Result<MiniApp> add(@RequestBody MiniApp miniApp) {
        try {
            MiniApp created = miniAppService.createMiniApp(miniApp);
            return Result.OK("新增成功，分配编号：" + created.getAppCode(), created);
        } catch (Exception e) {
            log.warn("新增小程序档案失败：{}", e.getMessage());
            return Result.error(e.getMessage());
        }
    }

    @AutoLog(value = "小程序管控-编辑")
    @Operation(summary = "小程序档案-编辑")
    @RequiresPermissions("miniApp:manage:edit")
    @RequestMapping(value = "/edit", method = {RequestMethod.PUT, RequestMethod.POST})
    public Result<String> edit(@RequestBody MiniApp miniApp) {
        try {
            miniAppService.updateMiniApp(miniApp);
            return Result.OK("编辑成功");
        } catch (Exception e) {
            log.warn("编辑小程序档案失败：{}", e.getMessage());
            return Result.error(e.getMessage());
        }
    }

    @AutoLog(value = "小程序管控-删除")
    @Operation(summary = "小程序档案-删除（仅软删除档案，绝不删除业务表）")
    @RequiresPermissions("miniApp:manage:delete")
    @DeleteMapping("/delete")
    public Result<String> delete(@RequestParam(name = "id") String id) {
        miniAppService.softDeleteByIds(List.of(id));
        return Result.OK("删除成功（仅移除管控档案，未删除任何业务数据表）");
    }

    @AutoLog(value = "小程序管控-批量删除")
    @Operation(summary = "小程序档案-批量删除")
    @RequiresPermissions("miniApp:manage:deleteBatch")
    @DeleteMapping("/deleteBatch")
    public Result<String> deleteBatch(@RequestParam(name = "ids") String ids) {
        miniAppService.softDeleteByIds(Arrays.asList(ids.split(",")));
        return Result.OK("批量删除成功（未删除任何业务数据表）");
    }

    @AutoLog(value = "小程序管控-开关变更")
    @Operation(summary = "小程序档案-变更开关")
    @RequiresPermissions("miniApp:manage:switch")
    @PostMapping("/changeSwitch")
    public Result<String> changeSwitch(@RequestBody Map<String, String> body) {
        try {
            miniAppService.changeSwitch(body.get("id"), body.get("status"),
                    body.get("wxLoginEnabled"), body.get("pwdLoginEnabled"));
            return Result.OK("开关已实时生效");
        } catch (Exception e) {
            return Result.error(e.getMessage());
        }
    }

    @Operation(summary = "小程序档案-测试微信配置")
    @RequiresPermissions("miniApp:manage:test")
    @PostMapping("/testWechatConfig")
    public Result<String> testWechatConfig(@RequestBody Map<String, String> body) {
        return miniAppService.testWechatConfig(body.get("id"), body.get("wechatAppid"), body.get("wechatSecret"));
    }

    @Operation(summary = "小程序档案-通过id查询")
    @GetMapping("/queryById")
    @RequiresPermissions("miniApp:manage:list")
    public Result<MiniApp> queryById(@RequestParam(name = "id") String id) {
        MiniApp miniApp = miniAppService.getById(id);
        if (miniApp == null) {
            return Result.error("未找到对应数据");
        }
        return Result.OK(miniAppService.maskSecret(miniApp));
    }
}
