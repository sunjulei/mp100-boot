package org.jeecg.modules.appcommon.service;

import com.baomidou.mybatisplus.extension.service.IService;
import org.jeecg.common.api.vo.Result;
import org.jeecg.modules.appcommon.entity.MiniApp;

import java.util.Collection;

public interface IMiniAppService extends IService<MiniApp> {

    String nextAppCode();

    MiniApp createMiniApp(MiniApp miniApp);

    void updateMiniApp(MiniApp miniApp);

    void changeSwitch(String id, String status, String wxLoginEnabled, String pwdLoginEnabled);

    void softDeleteByIds(Collection<String> ids);

    Result<String> testWechatConfig(String id, String wechatAppid, String wechatSecret);

    MiniApp getByAppCodeCached(String appCode);

    void evictCache(String appCode);

    MiniApp maskSecret(MiniApp miniApp);
}
