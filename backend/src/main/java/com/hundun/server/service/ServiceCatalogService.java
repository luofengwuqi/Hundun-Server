package com.hundun.server.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.hundun.server.common.CurrentUser;
import com.hundun.server.user.IdentityType;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 服务可见性计算（IMPLEMENTATION §6）：
 * 可见 = 各身份默认分类对应服务 ∪ 个人开通 − 个人关闭；A 类只对 ADMIN 生效，个人开通也不放行。
 * 个人覆盖优先于身份默认；每次请求实时查库，撤销身份或改授权立即生效。
 */
@Component
public class ServiceCatalogService {

    private final ServiceMapper serviceMapper;
    private final ServiceGrantMapper grantMapper;

    public ServiceCatalogService(ServiceMapper serviceMapper, ServiceGrantMapper grantMapper) {
        this.serviceMapper = serviceMapper;
        this.grantMapper = grantMapper;
    }

    public List<ServiceView> visibleFor(CurrentUser.Context user) {
        Set<String> categories = new HashSet<>();
        for (String raw : user.identities()) {
            IdentityType type = IdentityType.fromNameOrNull(raw);
            if (type != null) {
                categories.addAll(type.defaultCategories());
            }
        }

        Map<Long, Integer> grants = new HashMap<>();
        for (ServiceGrant grant : grantMapper.selectList(
                new LambdaQueryWrapper<ServiceGrant>().eq(ServiceGrant::getUserId, user.id()))) {
            grants.put(grant.getServiceId(), grant.getAllow() == null ? 0 : grant.getAllow());
        }

        // 先按 sort_order 升序，再把筹备中的整体挪到末尾：
        // preparing 不可点，排在可用服务后面才不让入口区被"看得见点不动"占住。
        List<Service> all = serviceMapper.selectList(
                new LambdaQueryWrapper<Service>().orderByAsc(Service::getSortOrder));
        all.sort(Comparator.comparingInt(
                (Service s) -> "preparing".equalsIgnoreCase(s.getStatus()) ? 1 : 0));
        List<ServiceView> visible = new ArrayList<>();
        for (Service service : all) {
            if (isVisible(service, categories, grants, user.isAdmin())) {
                visible.add(ServiceView.of(service));
            }
        }
        return visible;
    }

    private boolean isVisible(Service service, Set<String> categories, Map<Long, Integer> grants, boolean admin) {
        // 下线 = 前台彻底不出现（授权记录保留，重新上线即恢复）
        if (isOffline(service)) {
            return false;
        }
        // A 类只对 ADMIN 生效：即便个人开通也不得把 A 类开给非 ADMIN
        if ("A".equalsIgnoreCase(service.getCategory()) && !admin) {
            return false;
        }
        Integer allow = grants.get(service.getId());
        if (allow != null) {
            // 个人覆盖优先于身份默认：1 单独开通、0 单独关闭
            return allow == 1;
        }
        return categories.contains(service.getCategory());
    }

    private boolean isOffline(Service service) {
        return "offline".equalsIgnoreCase(service.getStatus());
    }
}
