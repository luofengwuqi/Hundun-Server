package com.hundun.server.admin.dto;

import java.util.List;

/**
 * 单个用户的详情：身份 + 已有的服务覆盖（allow=1 单独开通 / 0 单独关闭）。
 * 管理页靠 grants 回显开关，否则前端不知道"默认"和"已关"的区别。
 */
public record AdminUserDetail(AdminUserView user, List<GrantView> grants, List<ServiceAccessView> services) {

    public record GrantView(long serviceId, int allow) {
    }

    public record ServiceAccessView(long id, String code, String name, String status,
                                    boolean assignable, boolean defaultVisible) {
    }
}
