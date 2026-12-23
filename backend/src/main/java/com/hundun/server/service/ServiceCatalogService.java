package com.hundun.server.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.hundun.server.common.BusinessException;
import com.hundun.server.common.CurrentUser;
import com.hundun.server.common.ErrorCode;
import com.hundun.server.user.IdentityType;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/**
 * 服务可见性计算（IMPLEMENTATION §6）：按分类默认身份或服务指定的身份范围筛选。
 * A 类和受保护的站内路由只对 ADMIN 生效。
 * 个人覆盖优先于身份默认；每次请求实时查库，撤销身份或改授权立即生效。
 */
@Component
public class ServiceCatalogService {

    private final ServiceMapper serviceMapper;
    private final ServiceGrantMapper grantMapper;
    private final ServiceHelpMapper helpMapper;

    public ServiceCatalogService(ServiceMapper serviceMapper, ServiceGrantMapper grantMapper,
                                 ServiceHelpMapper helpMapper) {
        this.serviceMapper = serviceMapper;
        this.grantMapper = grantMapper;
        this.helpMapper = helpMapper;
    }

    public List<ServiceView> visibleFor(CurrentUser.Context user) {
        Map<Long, Integer> grants = grantsFor(user);
        var withHelp = helpMapper.enabledServiceIds();
        List<Service> all = serviceMapper.selectList(
                new LambdaQueryWrapper<Service>().orderByAsc(Service::getSortOrder, Service::getId));
        all.sort(Comparator.comparingInt(
                service -> "preparing".equalsIgnoreCase(service.getStatus()) ? 1 : 0));
        List<ServiceView> visible = new ArrayList<>();
        for (Service service : all) {
            if (isVisible(service, user, grants.get(service.getId()))) {
                visible.add(ServiceView.of(service, withHelp.contains(service.getId())));
            }
        }
        return visible;
    }

    public Service requireVisibleService(String code, CurrentUser.Context user) {
        Service service = serviceMapper.selectOne(new LambdaQueryWrapper<Service>()
                .eq(Service::getCode, code == null ? "" : code.toUpperCase(Locale.ROOT)));
        if (service == null || "offline".equalsIgnoreCase(service.getStatus())) {
            throw new BusinessException(ErrorCode.NOT_FOUND);
        }
        if (!isVisible(service, user, grantsFor(user).get(service.getId()))) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }
        return service;
    }

    private Map<Long, Integer> grantsFor(CurrentUser.Context user) {
        Map<Long, Integer> grants = new HashMap<>();
        for (ServiceGrant grant : grantMapper.selectList(
                new LambdaQueryWrapper<ServiceGrant>().eq(ServiceGrant::getUserId, user.id()))) {
            grants.put(grant.getServiceId(), grant.getAllow() == null ? 0 : grant.getAllow());
        }
        return grants;
    }

    public boolean allowsAccess(Service service, CurrentUser.Context user) {
        return !"offline".equalsIgnoreCase(service.getStatus())
                && (user.isAdmin() || (!"A".equalsIgnoreCase(service.getCategory())
                        && !ServiceEntryType.isAdminRoute(service.getUrl())));
    }

    public boolean visibleByIdentity(Service service, CurrentUser.Context user) {
        if (user.isAdmin()) {
            return true;
        }
        List<String> visibleIdentities = service.visibleIdentityList();
        return user.identities().stream()
                .map(IdentityType::fromNameOrNull)
                .filter(Objects::nonNull)
                .anyMatch(identity -> visibleIdentities.isEmpty()
                        ? identity.defaultCategories().contains(service.getCategory())
                        : visibleIdentities.contains(identity.name()));
    }

    private boolean isVisible(Service service, CurrentUser.Context user, Integer allow) {
        return allowsAccess(service, user)
                && (allow == null ? visibleByIdentity(service, user) : allow == 1);
    }
}
