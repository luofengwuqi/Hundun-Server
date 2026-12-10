package com.hundun.server.post;

import java.time.LocalDateTime;

/** 对外的内容视图；正文与封面都在这里，前端直接渲染。 */
public record PostView(
        long id,
        String type,
        String title,
        String content,
        String coverUrl,
        int pinned,
        String status,
        LocalDateTime publishedAt,
        LocalDateTime updatedAt
) {

    public static PostView of(Post post) {
        return new PostView(
                post.getId(),
                post.getType(),
                post.getTitle(),
                post.getContent(),
                post.getCoverUrl(),
                post.getPinned() == null ? 0 : post.getPinned(),
                post.getStatus(),
                post.getPublishedAt(),
                post.getUpdatedAt());
    }
}
