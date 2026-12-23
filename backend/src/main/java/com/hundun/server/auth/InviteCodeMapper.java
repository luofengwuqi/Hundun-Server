package com.hundun.server.auth;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

public interface InviteCodeMapper extends BaseMapper<InviteCode> {

    @Select("SELECT * FROM invite_codes WHERE id = #{id} FOR UPDATE")
    InviteCode lockById(@Param("id") long id);

    /**
     * 原子占用一次使用额度：未过期且未用尽才 +1，返回受影响行数（0 = 未占到）。
     * 并发注册靠这条 UPDATE 保证 max_uses 不被超用。
     */
    @Update("UPDATE invite_codes SET used_count = used_count + 1 "
            + "WHERE id = #{id} AND used_count < max_uses "
            + "AND (expires_at IS NULL OR expires_at > NOW())")
    int claim(@Param("id") long id);
}
