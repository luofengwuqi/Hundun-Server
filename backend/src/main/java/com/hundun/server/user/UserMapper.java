package com.hundun.server.user;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

public interface UserMapper extends BaseMapper<User> {

    @Select("SELECT * FROM users WHERE id = #{id} FOR UPDATE")
    User lockById(long id);

    @Update("UPDATE users SET last_login_at = CURRENT_TIMESTAMP, updated_at = updated_at WHERE id = #{id}")
    void recordLogin(long id);
}
