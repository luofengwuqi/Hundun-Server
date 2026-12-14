package com.hundun.server.about;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.hundun.server.about.dto.AboutBundle;
import com.hundun.server.about.dto.AboutItemView;
import com.hundun.server.about.dto.AboutPatchRequest;
import com.hundun.server.about.dto.AboutRequest;
import com.hundun.server.admin.AdminLogWriter;
import com.hundun.server.common.BusinessException;
import com.hundun.server.common.CurrentUser;
import com.hundun.server.common.ErrorCode;
import com.hundun.server.common.RequestUtil;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 关于屏内容读写：公开侧只吐 visible，管理侧三张表一套接口。
 * 分层与 posts / service 一致：Controller 收参数、Service 校验 + 落库、Mapper 只做 SQL。
 */
@Service
public class AboutService {

    private final AboutHonorMapper honorMapper;
    private final AboutWorkMapper workMapper;
    private final AboutSocialMapper socialMapper;
    private final AdminLogWriter logWriter;

    public AboutService(AboutHonorMapper honorMapper, AboutWorkMapper workMapper,
                        AboutSocialMapper socialMapper, AdminLogWriter logWriter) {
        this.honorMapper = honorMapper;
        this.workMapper = workMapper;
        this.socialMapper = socialMapper;
        this.logWriter = logWriter;
    }

    /* ---------- 公开侧 ---------- */

    public AboutBundle publicBundle() {
        return new AboutBundle(
                visibleHonors().stream().map(AboutItemView::of).toList(),
                visibleWorks().stream().map(AboutItemView::of).toList(),
                visibleSocials().stream().map(AboutItemView::of).toList());
    }

    /* ---------- 管理侧 ---------- */

    public List<AboutItemView> adminList(AboutKind kind) {
        return switch (kind) {
            case HONORS -> ordered(honorMapper, false).stream().map(AboutItemView::of).toList();
            case WORKS -> ordered(workMapper, false).stream().map(AboutItemView::of).toList();
            case SOCIALS -> ordered(socialMapper, false).stream().map(AboutItemView::of).toList();
        };
    }

    @Transactional
    public AboutItemView create(CurrentUser.Context actor, AboutKind kind, AboutRequest request, HttpServletRequest http) {
        AboutItemView view = switch (kind) {
            case HONORS -> {
                AboutHonor h = new AboutHonor();
                h.setYear(require(request.year(), "年份不能为空"));
                h.setText(require(request.text(), "荣誉内容不能为空"));
                applyOrderAndVisible(h::setSortOrder, h::setVisible, request);
                honorMapper.insert(h);
                yield AboutItemView.of(honorMapper.selectById(h.getId()));
            }
            case WORKS -> {
                AboutWork w = new AboutWork();
                w.setName(require(request.name(), "名称不能为空"));
                w.setTag(blankToNull(request.tag()));
                w.setHref(requireUrl(request.href(), "跳转地址不能为空"));
                w.setDescription(blankToNull(request.description()));
                applyOrderAndVisible(w::setSortOrder, w::setVisible, request);
                workMapper.insert(w);
                yield AboutItemView.of(workMapper.selectById(w.getId()));
            }
            case SOCIALS -> {
                AboutSocial s = new AboutSocial();
                s.setTitle(require(request.title(), "标题不能为空"));
                s.setAlt(require(request.alt(), "图片说明不能为空"));
                s.setIconUrl(requireIcon(request.iconUrl()));
                s.setHref(requireUrl(request.href(), "跳转地址不能为空"));
                applyOrderAndVisible(s::setSortOrder, s::setVisible, request);
                socialMapper.insert(s);
                yield AboutItemView.of(socialMapper.selectById(s.getId()));
            }
        };
        writeLog(actor, kind, "CREATE", view.id(), view, http);
        return view;
    }

    @Transactional
    public AboutItemView update(CurrentUser.Context actor, AboutKind kind, long id,
                                AboutRequest request, HttpServletRequest http) {
        AboutItemView view = switch (kind) {
            case HONORS -> {
                AboutHonor h = honorMapper.selectById(id);
                if (h == null) throw notFound();
                if (request.year() != null) h.setYear(require(request.year(), "年份不能为空"));
                if (request.text() != null) h.setText(require(request.text(), "荣誉内容不能为空"));
                applyOrderAndVisible(h::setSortOrder, h::setVisible, request);
                honorMapper.updateById(h);
                yield AboutItemView.of(honorMapper.selectById(id));
            }
            case WORKS -> {
                AboutWork w = workMapper.selectById(id);
                if (w == null) throw notFound();
                if (request.name() != null) w.setName(require(request.name(), "名称不能为空"));
                if (request.tag() != null) w.setTag(blankToNull(request.tag()));
                if (request.href() != null) w.setHref(requireUrl(request.href(), "跳转地址不能为空"));
                if (request.description() != null) w.setDescription(blankToNull(request.description()));
                applyOrderAndVisible(w::setSortOrder, w::setVisible, request);
                workMapper.updateById(w);
                yield AboutItemView.of(workMapper.selectById(id));
            }
            case SOCIALS -> {
                AboutSocial s = socialMapper.selectById(id);
                if (s == null) throw notFound();
                if (request.title() != null) s.setTitle(require(request.title(), "标题不能为空"));
                if (request.alt() != null) s.setAlt(require(request.alt(), "图片说明不能为空"));
                if (request.iconUrl() != null) s.setIconUrl(requireIcon(request.iconUrl()));
                if (request.href() != null) s.setHref(requireUrl(request.href(), "跳转地址不能为空"));
                applyOrderAndVisible(s::setSortOrder, s::setVisible, request);
                socialMapper.updateById(s);
                yield AboutItemView.of(socialMapper.selectById(id));
            }
        };
        writeLog(actor, kind, "UPDATE", id, view, http);
        return view;
    }

    @Transactional
    public void delete(CurrentUser.Context actor, AboutKind kind, long id, HttpServletRequest http) {
        switch (kind) {
            case HONORS -> {
                if (honorMapper.selectById(id) == null) throw notFound();
                honorMapper.deleteById(id);
            }
            case WORKS -> {
                if (workMapper.selectById(id) == null) throw notFound();
                workMapper.deleteById(id);
            }
            case SOCIALS -> {
                if (socialMapper.selectById(id) == null) throw notFound();
                socialMapper.deleteById(id);
            }
        }
        writeLog(actor, kind, "DELETE", id, null, http);
    }

    @Transactional
    public AboutItemView patch(CurrentUser.Context actor, AboutKind kind, long id,
                               AboutPatchRequest request, HttpServletRequest http) {
        if (request.sortOrder() == null && request.visible() == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "至少传 sortOrder 或 visible");
        }
        AboutItemView view = switch (kind) {
            case HONORS -> {
                AboutHonor h = honorMapper.selectById(id);
                if (h == null) throw notFound();
                if (request.sortOrder() != null) h.setSortOrder(request.sortOrder());
                if (request.visible() != null) h.setVisible(normalizeVisible(request.visible()));
                honorMapper.updateById(h);
                yield AboutItemView.of(honorMapper.selectById(id));
            }
            case WORKS -> {
                AboutWork w = workMapper.selectById(id);
                if (w == null) throw notFound();
                if (request.sortOrder() != null) w.setSortOrder(request.sortOrder());
                if (request.visible() != null) w.setVisible(normalizeVisible(request.visible()));
                workMapper.updateById(w);
                yield AboutItemView.of(workMapper.selectById(id));
            }
            case SOCIALS -> {
                AboutSocial s = socialMapper.selectById(id);
                if (s == null) throw notFound();
                if (request.sortOrder() != null) s.setSortOrder(request.sortOrder());
                if (request.visible() != null) s.setVisible(normalizeVisible(request.visible()));
                socialMapper.updateById(s);
                yield AboutItemView.of(socialMapper.selectById(id));
            }
        };
        writeLog(actor, kind, "PATCH", id, view, http);
        return view;
    }

    /* ---------- 查询辅助 ---------- */

    private List<AboutHonor> visibleHonors() {
        return ordered(honorMapper, true);
    }

    private List<AboutWork> visibleWorks() {
        return ordered(workMapper, true);
    }

    private List<AboutSocial> visibleSocials() {
        return ordered(socialMapper, true);
    }

    /** visibleOnly=true 时只取 visible=1；排序统一 sort_order ASC, id ASC。 */
    private List<AboutHonor> ordered(AboutHonorMapper mapper, boolean visibleOnly) {
        LambdaQueryWrapper<AboutHonor> query = new LambdaQueryWrapper<AboutHonor>()
                .eq(visibleOnly, AboutHonor::getVisible, 1)
                .orderByAsc(AboutHonor::getSortOrder).orderByAsc(AboutHonor::getId);
        return mapper.selectList(query);
    }

    private List<AboutWork> ordered(AboutWorkMapper mapper, boolean visibleOnly) {
        LambdaQueryWrapper<AboutWork> query = new LambdaQueryWrapper<AboutWork>()
                .eq(visibleOnly, AboutWork::getVisible, 1)
                .orderByAsc(AboutWork::getSortOrder).orderByAsc(AboutWork::getId);
        return mapper.selectList(query);
    }

    private List<AboutSocial> ordered(AboutSocialMapper mapper, boolean visibleOnly) {
        LambdaQueryWrapper<AboutSocial> query = new LambdaQueryWrapper<AboutSocial>()
                .eq(visibleOnly, AboutSocial::getVisible, 1)
                .orderByAsc(AboutSocial::getSortOrder).orderByAsc(AboutSocial::getId);
        return mapper.selectList(query);
    }

    /* ---------- 校验 ---------- */

    private void applyOrderAndVisible(java.util.function.Consumer<Integer> setOrder,
                                      java.util.function.Consumer<Integer> setVisible,
                                      AboutRequest request) {
        setOrder.accept(request.sortOrder() == null ? 0 : request.sortOrder());
        setVisible.accept(request.visible() == null ? 1 : normalizeVisible(request.visible()));
    }

    private int normalizeVisible(Integer value) {
        if (value == null || (value != 0 && value != 1)) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "visible 只能是 0 或 1");
        }
        return value;
    }

    private String require(String value, String message) {
        if (value == null || value.isBlank()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, message);
        }
        return value.trim();
    }

    /** URL 宽松校验：允许站内路径（/ 开头）或 http(s):// 开头。 */
    private String requireUrl(String value, String message) {
        String url = require(value, message);
        if (!url.startsWith("/") && !url.matches("(?i)^https?://\\S+$")) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "地址需以 / 或 http(s):// 开头");
        }
        return url;
    }

    /** 图标可以是站内路径或完整 URL，宽松校验同上。 */
    private String requireIcon(String value) {
        return requireUrl(value, "图标路径不能为空");
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private BusinessException notFound() {
        return new BusinessException(ErrorCode.NOT_FOUND, "内容不存在");
    }

    private void writeLog(CurrentUser.Context actor, AboutKind kind, String action,
                          Long id, AboutItemView view, HttpServletRequest http) {
        String label = view == null ? "" : switch (kind) {
            case HONORS -> view.text();
            case WORKS -> view.name();
            case SOCIALS -> view.title();
        };
        logWriter.write(actor, "ABOUT_" + action, kind.name().toLowerCase() + "#" + id,
                label == null ? "" : label, RequestUtil.clientIp(http));
    }
}
