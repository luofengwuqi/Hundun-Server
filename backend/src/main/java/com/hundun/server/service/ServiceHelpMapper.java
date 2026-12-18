package com.hundun.server.service;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Select;

import java.util.Set;

public interface ServiceHelpMapper extends BaseMapper<ServiceHelp> {

    @Select("SELECT service_id FROM service_help WHERE enabled = TRUE")
    Set<Long> enabledServiceIds();
}
