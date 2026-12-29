package com.hundun.server.license;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

interface SoftwareActivationCodeMapper extends BaseMapper<SoftwareActivationCode> {

    @Select("SELECT * FROM software_activation_codes WHERE code = #{code} FOR UPDATE")
    SoftwareActivationCode lockByCode(String code);

    @Select("SELECT * FROM software_activation_codes WHERE id = #{id} FOR UPDATE")
    SoftwareActivationCode lockById(long id);

    @Update("UPDATE software_activation_codes SET device = #{device}, bound_at = #{boundAt} WHERE id = #{id}")
    int bind(long id, String device, long boundAt);

    @Update("UPDATE software_activation_codes SET enabled = #{enabled} WHERE id = #{id}")
    int setEnabled(long id, boolean enabled);
}
