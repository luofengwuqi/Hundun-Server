package com.hundun.server.auth;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("invite_codes")
public class InviteCode {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String code;

    /** 逗号分隔，如 FRIEND,ENGINEER */
    private String presetIdentities;

    private Integer maxUses;

    private Integer usedCount;

    private LocalDateTime expiresAt;

    private Long createdBy;

    private LocalDateTime createdAt;
}
