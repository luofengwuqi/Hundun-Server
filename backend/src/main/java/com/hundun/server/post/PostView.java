package com.hundun.server.post;

import java.time.LocalDateTime;
import java.util.List;

/** 对外的内容视图；正文与封面都在这里，前端直接渲染。 */
public record PostView(
        long id,
        String type,
        String title,
        String content,
        String coverUrl,
        List<String> imageUrls,
        int pinned,
        String status,
        LocalDateTime publishedAt,
        LocalDateTime updatedAt
) {

    public static PostView of(Post post, List<String> imageUrls) {
        return new PostView(
                post.getId(),
                post.getType(),
                post.getTitle(),
                post.getContent(),
                post.getCoverUrl(),
                List.copyOf(imageUrls),
                post.getPinned() == null ? 0 : post.getPinned(),
                post.getStatus(),
                post.getPublishedAt(),
                post.getUpdatedAt());
    }
}
