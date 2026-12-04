package com.hundun.server.auth;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("invite_uses")
public class InviteUse {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long inviteId;

    private Long userId;

    private LocalDateTime usedAt;
}
