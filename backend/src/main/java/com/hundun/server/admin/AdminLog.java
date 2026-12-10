package com.hundun.server.admin;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 管理操作日志。只记录"谁对谁做了什么"，不做 SQL 级审计（那是底座的做法，这里用不上）。
 */
@Data
@TableName("admin_logs")
public class AdminLog {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long actorId;

    /** 冗余存名字：用户改名后旧日志仍然读得懂 */
    private String actorName;

    /** USER_IDENTITIES / SERVICE_GRANT / INVITE_CREATE */
    private String action;

    /** 目标描述：用户名或邀请码 */
    private String target;

    /** 变更前后，如 "GUEST → ADMIN,ENGINEER" */
    private String detail;

    private String ip;

    /** 1 成功, 0 失败 */
    private Integer ok;

    private LocalDateTime createdAt;
}
