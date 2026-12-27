package org.jeecg.modules.appcommon.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Select;
import org.jeecg.modules.appcommon.entity.MiniApp;

public interface MiniAppMapper extends BaseMapper<MiniApp> {

    @Select("SELECT MAX(CAST(SUBSTRING(app_code, 4) AS UNSIGNED)) FROM admin_mini_app")
    Integer selectMaxAppCodeNum();
}
