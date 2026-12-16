package com.hundun.server.admin;

import com.hundun.server.admin.dto.PageResult;
import com.hundun.server.common.ApiResponse;
import com.hundun.server.common.CurrentUser;
import com.hundun.server.common.RequestUtil;
import com.hundun.server.post.PostService;
import com.hundun.server.post.PostView;
import com.hundun.server.post.dto.PostRequest;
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

/** 第五屏内容的管理端：列表含草稿，能建、能改、能删。 */
@RestController
@RequestMapping("/api/admin/posts")
public class AdminPostController {

    private final PostService postService;
    private final RequestUtil requestUtil;

    public AdminPostController(PostService postService, RequestUtil requestUtil) {
        this.postService = postService;
        this.requestUtil = requestUtil;
    }

    @GetMapping
    public ApiResponse<PageResult<PostView>> list(@RequestParam(required = false) String type,
                                                  @RequestParam(required = false) String status,
                                                  @RequestParam(defaultValue = "1") int page,
                                                  @RequestParam(defaultValue = "20") int size) {
        CurrentUser.requireAdmin();
        return ApiResponse.ok(postService.adminList(type, status, page, size));
    }

    @PostMapping
    public ApiResponse<PostView> create(@Valid @RequestBody PostRequest request, HttpServletRequest http) {
        CurrentUser.Context actor = CurrentUser.requireAdmin();
        return ApiResponse.ok(postService.create(actor, request, requestUtil.clientIp(http)));
    }

    @PatchMapping("/{id}")
    public ApiResponse<PostView> update(@PathVariable long id,
                                        @Valid @RequestBody PostRequest request,
                                        HttpServletRequest http) {
        CurrentUser.Context actor = CurrentUser.requireAdmin();
        return ApiResponse.ok(postService.update(actor, id, request, requestUtil.clientIp(http)));
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable long id, HttpServletRequest http) {
        CurrentUser.Context actor = CurrentUser.requireAdmin();
        postService.delete(actor, id, requestUtil.clientIp(http));
        return ApiResponse.ok();
    }
}
