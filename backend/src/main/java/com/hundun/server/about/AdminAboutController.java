package com.hundun.server.about;

import com.hundun.server.about.dto.AboutItemView;
import com.hundun.server.about.dto.AboutPatchRequest;
import com.hundun.server.about.dto.AboutRequest;
import com.hundun.server.common.ApiResponse;
import com.hundun.server.common.CurrentUser;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 关于屏内容管理（一套 controller 管三类）。
 * kind 只能是 honors / works / socials，其他值 400；全部接口 ADMIN 鉴权。
 */
@RestController
@RequestMapping("/api/admin/about")
public class AdminAboutController {

    private final AboutService aboutService;

    public AdminAboutController(AboutService aboutService) {
        this.aboutService = aboutService;
    }

    @GetMapping("/{kind}")
    public ApiResponse<List<AboutItemView>> list(@PathVariable String kind) {
        CurrentUser.requireAdmin();
        return ApiResponse.ok(aboutService.adminList(AboutKind.parse(kind)));
    }

    @PostMapping("/{kind}")
    public ApiResponse<AboutItemView> create(@PathVariable String kind,
                                             @Valid @RequestBody AboutRequest request,
                                             HttpServletRequest http) {
        CurrentUser.Context actor = CurrentUser.requireAdmin();
        return ApiResponse.ok(aboutService.create(actor, AboutKind.parse(kind), request, http));
    }

    @PutMapping("/{kind}/{id}")
    public ApiResponse<AboutItemView> update(@PathVariable String kind, @PathVariable long id,
                                             @Valid @RequestBody AboutRequest request,
                                             HttpServletRequest http) {
        CurrentUser.Context actor = CurrentUser.requireAdmin();
        return ApiResponse.ok(aboutService.update(actor, AboutKind.parse(kind), id, request, http));
    }

    @DeleteMapping("/{kind}/{id}")
    public ApiResponse<Void> delete(@PathVariable String kind, @PathVariable long id,
                                    HttpServletRequest http) {
        CurrentUser.Context actor = CurrentUser.requireAdmin();
        aboutService.delete(actor, AboutKind.parse(kind), id, http);
        return ApiResponse.ok();
    }

    @PatchMapping("/{kind}/{id}")
    public ApiResponse<AboutItemView> patch(@PathVariable String kind, @PathVariable long id,
                                            @Valid @RequestBody AboutPatchRequest request,
                                            HttpServletRequest http) {
        CurrentUser.Context actor = CurrentUser.requireAdmin();
        return ApiResponse.ok(aboutService.patch(actor, AboutKind.parse(kind), id, request, http));
    }
}
