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

@Component
public class ServiceCatalogService {

    public static final String THOUGHT_SERVICE_CODE = "A3";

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
                && (user.isAdmin() || !isAdminOnly(service));
    }

    public boolean isAdminOnly(Service service) {
        if (THOUGHT_SERVICE_CODE.equals(service.getCode()) && "/write".equals(service.getUrl())) return false;
        return "A".equalsIgnoreCase(service.getCategory()) || ServiceEntryType.isAdminRoute(service.getUrl());
    }

    public void initializeGrants(long userId, List<IdentityType> presets) {
        for (Service service : serviceMapper.selectList(null)) {
            if (isAdminOnly(service) || !includedInPreset(service, presets)) continue;
            ServiceGrant grant = new ServiceGrant();
            grant.setUserId(userId);
            grant.setServiceId(service.getId());
            grant.setAllow(1);
            grantMapper.insert(grant);
        }
    }

    private boolean includedInPreset(Service service, List<IdentityType> presets) {
        if (presets.contains(IdentityType.ADMIN)) return true;
        List<String> visibleIdentities = service.visibleIdentityList();
        return presets.stream()
                .anyMatch(identity -> visibleIdentities.isEmpty()
                        ? identity.defaultCategories().contains(service.getCategory())
                        : visibleIdentities.contains(identity.name()));
    }

    public boolean defaultAccess(Service service, CurrentUser.Context user) {
        return isAdminOnly(service) && user.isAdmin();
    }

    private boolean isVisible(Service service, CurrentUser.Context user, Integer allow) {
        return allowsAccess(service, user)
                && (allow == null ? defaultAccess(service, user) : allow == 1);
    }
}
