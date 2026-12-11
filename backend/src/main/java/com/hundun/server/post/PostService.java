package com.hundun.server.post;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.hundun.server.admin.AdminLogWriter;
import com.hundun.server.admin.dto.PageResult;
import com.hundun.server.common.BusinessException;
import com.hundun.server.common.CurrentUser;
import com.hundun.server.common.ErrorCode;
import com.hundun.server.post.dto.PostRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 内容读写。公开侧只吐 published；管理侧能看草稿、能改能删。
 * 规则照 IMPLEMENTATION §4：公告/日志必须有标题，碎碎念不许有；置顶只对公告生效。
 */
@Service
public class PostService {

    private static final int MAX_PUBLIC_LIMIT = 50;
    private static final int MAX_PAGE_SIZE = 100;

    private final PostMapper postMapper;
    private final AdminLogWriter logWriter;

    public PostService(PostMapper postMapper, AdminLogWriter logWriter) {
        this.postMapper = postMapper;
        this.logWriter = logWriter;
    }

    /* ---------- 公开侧（登录即可看） ---------- */

    /** type 为空时三类各取 limit 条，返回 {ANNOUNCEMENT:[],THOUGHT:[],LOG:[]}；给了 type 则只返回该类的数组。 */
    public Object listPublished(String type, int limit) {
        int take = Math.min(MAX_PUBLIC_LIMIT, Math.max(1, limit));
        if (type == null || type.isBlank()) {
            Map<String, List<PostView>> grouped = new LinkedHashMap<>();
            for (PostType postType : PostType.values()) {
                grouped.put(postType.name(), publishedOf(postType, take));
            }
            return grouped;
        }
        return publishedOf(PostType.parse(type), take);
    }

    public PostView getPublished(long id) {
        Post post = postMapper.selectById(id);
        if (post == null || !"published".equals(post.getStatus())) {
            throw new BusinessException(ErrorCode.NOT_FOUND);
        }
        return PostView.of(post);
    }

    private List<PostView> publishedOf(PostType type, int take) {
        LambdaQueryWrapper<Post> query = new LambdaQueryWrapper<Post>()
                .eq(Post::getType, type.name())
                .eq(Post::getStatus, "published");
        if (type == PostType.ANNOUNCEMENT) {
            query.orderByDesc(Post::getPinned);
        }
        query.orderByDesc(Post::getPublishedAt).orderByDesc(Post::getId)
                .last("LIMIT " + take);
        return postMapper.selectList(query).stream().map(PostView::of).toList();
    }

    /* ---------- 管理侧 ---------- */

    public PageResult<PostView> adminList(String type, String status, int page, int size) {
        int p = Math.max(1, page);
        int s = Math.min(MAX_PAGE_SIZE, Math.max(1, size));

        LambdaQueryWrapper<Post> query = new LambdaQueryWrapper<>();
        if (type != null && !type.isBlank()) {
            query.eq(Post::getType, PostType.parse(type).name());
        }
        if (status != null && !status.isBlank()) {
            query.eq(Post::getStatus, normalizeStatus(status));
        }
        long total = postMapper.selectCount(query);
        query.orderByDesc(Post::getPinned).orderByDesc(Post::getPublishedAt).orderByDesc(Post::getId)
                .last("LIMIT " + s + " OFFSET " + (p - 1) * s);
        List<PostView> views = postMapper.selectList(query).stream().map(PostView::of).toList();
        return new PageResult<>(views, total, p, s);
    }

    @Transactional
    public PostView create(CurrentUser.Context actor, PostRequest request, String ip) {
        PostType type = PostType.parse(request.type());
        String content = requireContent(request.content());
        String title = normalizeTitle(type, request.title());
        int pinned = normalizePinned(type, request.pinned());
        String status = request.status() == null || request.status().isBlank()
                ? "published"
                : normalizeStatus(request.status());

        Post post = new Post();
        post.setType(type.name());
        post.setTitle(title);
        post.setContent(content);
        post.setCoverUrl(blankToNull(request.coverUrl()));
        post.setPinned(pinned);
        post.setStatus(status);
        post.setPublishedAt(resolvePublishedAt(status, request.publishedAt()));
        post.setAuthorId(actor.id());
        postMapper.insert(post);

        logWriter.write(actor, "POST_CREATE", type.name() + "#" + post.getId(),
                summarize(type, title, status), ip);
        return PostView.of(postMapper.selectById(post.getId()));
    }

    @Transactional
    public PostView update(CurrentUser.Context actor, long id, PostRequest request, String ip) {
        Post post = postMapper.selectById(id);
        if (post == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "内容不存在");
        }
        PostType type = PostType.parse(post.getType());
        if (request.type() != null && !request.type().isBlank()
                && !PostType.parse(request.type()).equals(type)) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "内容类型不可修改");
        }

        if (request.content() != null) {
            post.setContent(requireContent(request.content()));
        }
        if (request.title() != null || request.content() != null) {
            String title = request.title() != null ? request.title() : post.getTitle();
            post.setTitle(normalizeTitle(type, title));
        }
        if (request.coverUrl() != null) {
            post.setCoverUrl(blankToNull(request.coverUrl()));
        }
        if (request.pinned() != null) {
            post.setPinned(normalizePinned(type, request.pinned()));
        }
        if (request.status() != null && !request.status().isBlank()) {
            String status = normalizeStatus(request.status());
            post.setStatus(status);
            post.setPublishedAt(resolvePublishedAt(status, request.publishedAt()));
        } else if (request.publishedAt() != null) {
            post.setPublishedAt(request.publishedAt());
        }

        postMapper.updateById(post);
        logWriter.write(actor, "POST_UPDATE", type.name() + "#" + id,
                summarize(type, post.getTitle(), post.getStatus()), ip);
        return PostView.of(postMapper.selectById(id));
    }

    @Transactional
    public void delete(CurrentUser.Context actor, long id, String ip) {
        Post post = postMapper.selectById(id);
        if (post == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "内容不存在");
        }
        postMapper.deleteById(id);
        logWriter.write(actor, "POST_DELETE", post.getType() + "#" + id,
                post.getTitle() == null ? "（无标题）" : post.getTitle(), ip);
    }

    /* ---------- 校验 ---------- */

    private String requireContent(String content) {
        if (content == null || content.isBlank()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "正文不能为空");
        }
        return content.trim();
    }

    private String normalizeTitle(PostType type, String title) {
        String value = title == null ? "" : title.trim();
        if (type.requiresTitle()) {
            if (value.isEmpty()) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "公告与日志必须有标题");
            }
            return value;
        }
        if (!value.isEmpty()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "碎碎念不要标题");
        }
        return null;
    }

    private int normalizePinned(PostType type, Boolean pinned) {
        boolean value = Boolean.TRUE.equals(pinned);
        if (value && type != PostType.ANNOUNCEMENT) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "只有公告可以置顶");
        }
        return value ? 1 : 0;
    }

    private String normalizeStatus(String status) {
        String value = status.trim().toLowerCase();
        if (!value.equals("published") && !value.equals("draft")) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "状态只能是 published 或 draft");
        }
        return value;
    }

    private LocalDateTime resolvePublishedAt(String status, LocalDateTime given) {
        if (!"published".equals(status)) {
            return given;
        }
        return given == null ? LocalDateTime.now() : given;
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private String summarize(PostType type, String title, String status) {
        String name = switch (type) {
            case ANNOUNCEMENT -> "公告";
            case THOUGHT -> "碎碎念";
            case LOG -> "日志";
        };
        String head = title == null || title.isBlank() ? "（无标题）" : title;
        return name + " · " + head + " · " + ("draft".equals(status) ? "草稿" : "已发布");
    }
}
