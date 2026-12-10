package com.hundun.server.post;

import com.hundun.server.common.ApiResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 门厅第五屏的数据源（登录可见）。
 * /api/posts?type=xxx → 数组；不带 type → {ANNOUNCEMENT:[],THOUGHT:[],LOG:[]}。
 */
@RestController
@RequestMapping("/api")
public class PostController {

    private final PostService postService;

    public PostController(PostService postService) {
        this.postService = postService;
    }

    @GetMapping("/posts")
    public ApiResponse<Object> posts(@RequestParam(required = false) String type,
                                     @RequestParam(defaultValue = "20") int limit) {
        return ApiResponse.ok(postService.listPublished(type, limit));
    }

    @GetMapping("/posts/{id}")
    public ApiResponse<PostView> post(@PathVariable long id) {
        return ApiResponse.ok(postService.getPublished(id));
    }
}
