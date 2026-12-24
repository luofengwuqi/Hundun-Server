package com.hundun.server.post;

import com.hundun.server.common.ApiResponse;
import com.hundun.server.common.CurrentUser;
import com.hundun.server.common.RequestUtil;
import com.hundun.server.post.dto.PostRequest;
import com.hundun.server.service.ServiceEntryService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
public class ThoughtWriteController {

    private final PostService postService;
    private final ServiceEntryService entryService;
    private final RequestUtil requestUtil;

    public ThoughtWriteController(PostService postService, ServiceEntryService entryService, RequestUtil requestUtil) {
        this.postService = postService;
        this.entryService = entryService;
        this.requestUtil = requestUtil;
    }

    @PostMapping("/api/write/posts")
    public ApiResponse<PostView> publish(@Valid @RequestBody ThoughtRequest request, HttpServletRequest http) {
        CurrentUser.Context actor = CurrentUser.require();
        entryService.requireThoughtAccess(actor);
        var post = new PostRequest(PostType.THOUGHT.name(), null, request.content(), null,
                false, "published", null, request.imageUrls());
        return ApiResponse.ok(postService.create(actor, post, requestUtil.clientIp(http)));
    }

    public record ThoughtRequest(
            @Size(max = 65535, message = "正文过长") String content,
            @Size(max = 9, message = "碎碎念最多上传 9 张图片")
            List<@Size(max = 512, message = "图片地址不能超过 512 字符") String> imageUrls) {
    }
}
