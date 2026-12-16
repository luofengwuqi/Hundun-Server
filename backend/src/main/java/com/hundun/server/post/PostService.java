package com.hundun.server.post;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.hundun.server.admin.AdminLogWriter;
import com.hundun.server.admin.dto.PageResult;
import com.hundun.server.common.BusinessException;
import com.hundun.server.common.CurrentUser;
import com.hundun.server.common.ErrorCode;
import com.hundun.server.common.UrlValidator;
import com.hundun.server.post.dto.PostRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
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
    private static final int MAX_THOUGHT_IMAGES = 9;

    private final PostMapper postMapper;
    private final PostImageMapper postImageMapper;
    private final AdminLogWriter logWriter;

    public PostService(PostMapper postMapper, PostImageMapper postImageMapper, AdminLogWriter logWriter) {
        this.postMapper = postMapper;
        this.postImageMapper = postImageMapper;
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
        return toView(post);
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
        return toViews(postMapper.selectList(query));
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
                .last("LIMIT " + s + " OFFSET " + (p - 1L) * s);
        List<PostView> views = toViews(postMapper.selectList(query));
        return new PageResult<>(views, total, p, s);
    }

    @Transactional
    public PostView create(CurrentUser.Context actor, PostRequest request, String ip) {
        PostType type = PostType.parse(request.type());
        List<String> imageUrls = normalizeImageUrls(type, request.imageUrls());
        String content = requireContent(request.content(), type == PostType.THOUGHT && !imageUrls.isEmpty());
        String title = normalizeTitle(type, request.title());
        int pinned = normalizePinned(type, request.pinned());
        String status = request.status() == null || request.status().isBlank()
                ? "published"
                : normalizeStatus(request.status());

        Post post = new Post();
        post.setType(type.name());
        post.setTitle(title);
        post.setContent(content);
        post.setCoverUrl(normalizeCoverUrl(request.coverUrl()));
        post.setPinned(pinned);
        post.setStatus(status);
        post.setPublishedAt(resolvePublishedAt(status, request.publishedAt()));
        post.setAuthorId(actor.id());
        postMapper.insert(post);
        replaceImages(post.getId(), imageUrls);

        logWriter.write(actor, "POST_CREATE", type.name() + "#" + post.getId(),
                summarize(type, title, status), ip);
        return toView(postMapper.selectById(post.getId()));
    }

    @Transactional
    public PostView update(CurrentUser.Context actor, long id, PostRequest request, String ip) {
        Post post = postForUpdate(id);
        if (post == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "内容不存在");
        }
        PostType type = PostType.parse(post.getType());
        if (request.type() != null && !request.type().isBlank()
                && !PostType.parse(request.type()).equals(type)) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "内容类型不可修改");
        }

        List<String> nextImageUrls = request.imageUrls() == null
                ? imageUrls(id, true)
                : normalizeImageUrls(type, request.imageUrls());
        if (request.content() != null || request.imageUrls() != null) {
            String content = request.content() == null ? post.getContent() : request.content();
            String validatedContent = requireContent(content,
                    type == PostType.THOUGHT && !nextImageUrls.isEmpty());
            if (request.content() != null) {
                post.setContent(validatedContent);
            }
        }
        if (request.title() != null || request.content() != null) {
            String title = request.title() != null ? request.title() : post.getTitle();
            post.setTitle(normalizeTitle(type, title));
        }
        if (request.coverUrl() != null) {
            post.setCoverUrl(normalizeCoverUrl(request.coverUrl()));
        }
        if (request.imageUrls() != null) {
            replaceImages(id, nextImageUrls);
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
        return toView(postMapper.selectById(id));
    }

    @Transactional
    public void delete(CurrentUser.Context actor, long id, String ip) {
        Post post = postForUpdate(id);
        if (post == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "内容不存在");
        }
        postImageMapper.delete(new LambdaQueryWrapper<PostImage>().eq(PostImage::getPostId, id));
        postMapper.deleteById(id);
        logWriter.write(actor, "POST_DELETE", post.getType() + "#" + id,
                post.getTitle() == null ? "（无标题）" : post.getTitle(), ip);
    }

    /* ---------- 校验 ---------- */

    private String requireContent(String content, boolean allowEmpty) {
        String value = content == null ? "" : content.trim();
        if (value.isEmpty() && !allowEmpty) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "正文不能为空");
        }
        if (value.getBytes(StandardCharsets.UTF_8).length > 65535) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "正文不能超过 65535 UTF-8 字节");
        }
        return value;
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

    private String normalizeCoverUrl(String value) {
        return value == null || value.isBlank() ? null : UrlValidator.requireWebUrl(value);
    }

    private List<String> normalizeImageUrls(PostType type, List<String> imageUrls) {
        if (imageUrls == null || imageUrls.isEmpty()) {
            return List.of();
        }
        if (type != PostType.THOUGHT) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "只有碎碎念支持多图");
        }
        if (imageUrls.size() > MAX_THOUGHT_IMAGES) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "碎碎念最多上传 9 张图片");
        }
        List<String> normalized = new ArrayList<>(imageUrls.size());
        for (String imageUrl : imageUrls) {
            if (imageUrl == null || imageUrl.isBlank() || imageUrl.length() > 512) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "图片地址无效");
            }
            normalized.add(UrlValidator.requireWebUrl(imageUrl));
        }
        return List.copyOf(normalized);
    }

    private Post postForUpdate(long id) {
        return postMapper.selectOne(new LambdaQueryWrapper<Post>()
                .eq(Post::getId, id)
                .last("FOR UPDATE"));
    }

    private List<String> imageUrls(long postId) {
        return imageUrls(postId, false);
    }

    private List<String> imageUrls(long postId, boolean forUpdate) {
        LambdaQueryWrapper<PostImage> query = new LambdaQueryWrapper<PostImage>()
                .eq(PostImage::getPostId, postId)
                .orderByAsc(PostImage::getSortOrder)
                .orderByAsc(PostImage::getId);
        if (forUpdate) {
            query.last("FOR UPDATE");
        }
        return postImageMapper.selectList(query)
                .stream()
                .map(PostImage::getImageUrl)
                .toList();
    }

    private void replaceImages(long postId, List<String> imageUrls) {
        postImageMapper.delete(new LambdaQueryWrapper<PostImage>().eq(PostImage::getPostId, postId));
        for (int index = 0; index < imageUrls.size(); index++) {
            PostImage image = new PostImage();
            image.setPostId(postId);
            image.setImageUrl(imageUrls.get(index));
            image.setSortOrder(index);
            postImageMapper.insert(image);
        }
    }

    private PostView toView(Post post) {
        return PostView.of(post, imageUrls(post.getId()));
    }

    private List<PostView> toViews(List<Post> posts) {
        if (posts.isEmpty()) {
            return List.of();
        }
        List<Long> postIds = posts.stream().map(Post::getId).toList();
        Map<Long, List<String>> imagesByPost = new HashMap<>();
        postImageMapper.selectList(new LambdaQueryWrapper<PostImage>()
                        .in(PostImage::getPostId, postIds)
                        .orderByAsc(PostImage::getSortOrder)
                        .orderByAsc(PostImage::getId))
                .forEach(image -> imagesByPost.computeIfAbsent(image.getPostId(), ignored -> new ArrayList<>())
                        .add(image.getImageUrl()));
        return posts.stream()
                .map(post -> PostView.of(post, imagesByPost.getOrDefault(post.getId(), List.of())))
                .toList();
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
