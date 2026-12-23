package com.hundun.server.admin;

import com.hundun.server.admin.dto.AdminLogView;
import com.hundun.server.admin.dto.AdminUserDetail;
import com.hundun.server.admin.dto.AdminUserView;
import com.hundun.server.admin.dto.IdentitiesRequest;
import com.hundun.server.admin.dto.InviteCodeCreateRequest;
import com.hundun.server.admin.dto.InviteCodeView;
import com.hundun.server.admin.dto.PageResult;
import com.hundun.server.admin.dto.ServiceGrantRequest;
import com.hundun.server.admin.dto.ServiceAdminView;
import com.hundun.server.admin.dto.ServiceCreateRequest;
import com.hundun.server.admin.dto.ServiceUpdateRequest;
import com.hundun.server.admin.dto.UserProfileRequest;
import com.hundun.server.admin.dto.UserStatusRequest;
import com.hundun.server.common.ApiResponse;
import com.hundun.server.common.CurrentUser;
import com.hundun.server.common.RequestUtil;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 管理端接口（IMPLEMENTATION §4）。全部走 CurrentUser.requireAdmin()：
 * 未登录 401、非管理员 403，前端守卫只是体验，真正的闸门在这里。
 */
@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final AdminService adminService;
    private final RequestUtil requestUtil;

    public AdminController(AdminService adminService, RequestUtil requestUtil) {
        this.adminService = adminService;
        this.requestUtil = requestUtil;
    }

    @GetMapping("/users")
    public ApiResponse<PageResult<AdminUserView>> users(@RequestParam(defaultValue = "1") int page,
                                                        @RequestParam(defaultValue = "20") int size,
                                                        @RequestParam(required = false) String keyword) {
        CurrentUser.requireAdmin();
        return ApiResponse.ok(adminService.listUsers(page, size, keyword));
    }

    @GetMapping("/users/{id}")
    public ApiResponse<AdminUserDetail> userDetail(@PathVariable long id) {
        CurrentUser.requireAdmin();
        return ApiResponse.ok(adminService.userDetail(id));
    }

    @PatchMapping("/users/{id}/profile")
    public ApiResponse<Boolean> updateUserProfile(@PathVariable long id,
                                                  @Valid @RequestBody UserProfileRequest request,
                                                  HttpServletRequest http) {
        CurrentUser.Context actor = CurrentUser.requireAdmin();
        return ApiResponse.ok(adminService.updateUserProfile(actor, id, request, requestUtil.clientIp(http)));
    }

    @PatchMapping("/users/{id}/status")
    public ApiResponse<Void> setUserStatus(@PathVariable long id,
                                           @Valid @RequestBody UserStatusRequest request,
                                           HttpServletRequest http) {
        CurrentUser.Context actor = CurrentUser.requireAdmin();
        adminService.setUserStatus(actor, id, request.enabled(), requestUtil.clientIp(http));
        return ApiResponse.ok();
    }

    @DeleteMapping("/users/{id}")
    public ApiResponse<Void> deleteUser(@PathVariable long id, HttpServletRequest http) {
        CurrentUser.Context actor = CurrentUser.requireAdmin();
        adminService.deleteUser(actor, id, requestUtil.clientIp(http));
        return ApiResponse.ok();
    }

    @PatchMapping("/users/{id}/identities")
    public ApiResponse<List<String>> setIdentities(@PathVariable long id,
                                                   @RequestBody IdentitiesRequest request,
                                                   HttpServletRequest http) {
        CurrentUser.Context actor = CurrentUser.requireAdmin();
        List<String> identities = adminService.setIdentities(actor, id, request.identities(),
                requestUtil.clientIp(http));
        return ApiResponse.ok(identities);
    }

    @PatchMapping("/users/{id}/services")
    public ApiResponse<Void> setServiceGrant(@PathVariable long id,
                                             @RequestBody ServiceGrantRequest request,
                                             HttpServletRequest http) {
        CurrentUser.Context actor = CurrentUser.requireAdmin();
        adminService.setServiceGrant(actor, id, request, requestUtil.clientIp(http));
        return ApiResponse.ok();
    }

    @DeleteMapping("/users/{id}/services/{serviceId}")
    public ApiResponse<Void> clearServiceGrant(@PathVariable long id, @PathVariable long serviceId,
                                               HttpServletRequest http) {
        CurrentUser.Context actor = CurrentUser.requireAdmin();
        adminService.clearServiceGrant(actor, id, serviceId, requestUtil.clientIp(http));
        return ApiResponse.ok();
    }

    /** 管理页要列出所有服务（含自己看不到的 A 类），不能复用面向用户的 /api/services。 */
    @GetMapping("/services")
    public ApiResponse<List<ServiceAdminView>> services() {
        CurrentUser.requireAdmin();
        return ApiResponse.ok(adminService.services());
    }

    @PostMapping("/services")
    public ApiResponse<ServiceAdminView> createService(@RequestBody ServiceCreateRequest request,
                                                       HttpServletRequest http) {
        CurrentUser.Context actor = CurrentUser.requireAdmin();
        return ApiResponse.ok(adminService.createService(actor, request, requestUtil.clientIp(http)));
    }

    @PatchMapping("/services/{id}")
    public ApiResponse<ServiceAdminView> updateService(@PathVariable long id,
                                                       @RequestBody ServiceUpdateRequest request,
                                                       HttpServletRequest http) {
        CurrentUser.Context actor = CurrentUser.requireAdmin();
        return ApiResponse.ok(adminService.updateService(actor, id, request, requestUtil.clientIp(http)));
    }

    @GetMapping("/invite-codes")
    public ApiResponse<PageResult<InviteCodeView>> inviteCodes(@RequestParam(defaultValue = "1") int page,
                                                               @RequestParam(defaultValue = "20") int size) {
        CurrentUser.requireAdmin();
        return ApiResponse.ok(adminService.listInviteCodes(page, size));
    }

    @PostMapping("/invite-codes")
    public ApiResponse<InviteCodeView> createInviteCode(@RequestBody InviteCodeCreateRequest request,
                                                        HttpServletRequest http) {
        CurrentUser.Context actor = CurrentUser.requireAdmin();
        return ApiResponse.ok(adminService.createInviteCode(actor, request, requestUtil.clientIp(http)));
    }

    @DeleteMapping("/invite-codes/{id}")
    public ApiResponse<Void> deleteInviteCode(@PathVariable long id, HttpServletRequest http) {
        CurrentUser.Context actor = CurrentUser.requireAdmin();
        adminService.deleteInviteCode(actor, id, requestUtil.clientIp(http));
        return ApiResponse.ok();
    }

    @GetMapping("/logs")
    public ApiResponse<PageResult<AdminLogView>> logs(@RequestParam(defaultValue = "1") int page,
                                                      @RequestParam(defaultValue = "20") int size,
                                                      @RequestParam(required = false) String action) {
        CurrentUser.requireAdmin();
        return ApiResponse.ok(adminService.listLogs(page, size, action));
    }
}
