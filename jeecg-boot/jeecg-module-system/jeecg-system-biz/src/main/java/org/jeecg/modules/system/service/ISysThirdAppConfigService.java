package org.jeecg.modules.system.service;

import com.baomidou.mybatisplus.extension.service.IService;
import org.jeecg.config.oss.IStorageConfigProvider;
import org.jeecg.config.platform.IPlatformConfigProvider;
import org.jeecg.config.sms.ISmsConfigProvider;
import org.jeecg.modules.system.entity.SysThirdAppConfig;
import org.jeecg.modules.system.vo.thirdapp.ThirdPlatformConfigVO;

import java.util.List;

public interface ISysThirdAppConfigService extends IService<SysThirdAppConfig>, IStorageConfigProvider,
        ISmsConfigProvider, IPlatformConfigProvider {

    List<SysThirdAppConfig> getThirdConfigListByThirdType(int tenantId);

    SysThirdAppConfig getThirdConfigByThirdType(Integer tenantId, String thirdType);

    List<SysThirdAppConfig> getThirdAppConfigByClientId(String clientId);

    ThirdPlatformConfigVO getPlatformConfig(String thirdType);

    void savePlatformConfig(ThirdPlatformConfigVO input);
}
