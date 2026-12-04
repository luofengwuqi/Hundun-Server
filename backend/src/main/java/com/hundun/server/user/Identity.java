package com.hundun.server.user;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("identities")
public class Identity {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long userId;

    /** ADMIN / FRIEND / ENGINEER / GUEST */
    private String type;

    private LocalDateTime createdAt;
}
