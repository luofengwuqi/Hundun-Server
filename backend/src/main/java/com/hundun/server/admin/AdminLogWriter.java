package com.hundun.server.admin;

import com.hundun.server.common.CurrentUser;
import org.springframework.stereotype.Component;

/**
 * 管理操作落库的唯一入口。业务写操作与日志同事务，日志写不进就整体回滚。
 */
@Component
public class AdminLogWriter {

    private final AdminLogMapper logMapper;

    public AdminLogWriter(AdminLogMapper logMapper) {
        this.logMapper = logMapper;
    }

    public void write(CurrentUser.Context actor, String action, String target, String detail, String ip) {
        AdminLog log = new AdminLog();
        log.setActorId(actor.id());
        log.setActorName(actor.username());
        log.setAction(action);
        log.setTarget(target == null ? "" : target);
        log.setDetail(detail);
        log.setIp(ip);
        log.setOk(1);
        logMapper.insert(log);
    }
}
