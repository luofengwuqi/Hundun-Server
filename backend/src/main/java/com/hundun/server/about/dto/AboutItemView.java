package com.hundun.server.about.dto;

import com.hundun.server.about.AboutHonor;
import com.hundun.server.about.AboutSocial;
import com.hundun.server.about.AboutWork;

/**
 * 三类内容共用的管理端视图；公开屏按 kind 只取需要的字段。
 * 不适用的字段为 null（JSON 输出为 null，前端按 kind 忽略）。
 */
public record AboutItemView(
        Long id,
        String year,
        String text,
        String name,
        String tag,
        String href,
        String description,
        String title,
        String alt,
        String iconUrl,
        Integer sortOrder,
        Integer visible
) {

    public static AboutItemView of(AboutHonor h) {
        return new AboutItemView(h.getId(), h.getYear(), h.getText(),
                null, null, null, null, null, null, null,
                h.getSortOrder(), h.getVisible());
    }

    public static AboutItemView of(AboutWork w) {
        return new AboutItemView(w.getId(), null, null,
                w.getName(), w.getTag(), w.getHref(), w.getDescription(), null, null, null,
                w.getSortOrder(), w.getVisible());
    }

    public static AboutItemView of(AboutSocial s) {
        return new AboutItemView(s.getId(), null, null,
                null, null, s.getHref(), null, s.getTitle(), s.getAlt(), s.getIconUrl(),
                s.getSortOrder(), s.getVisible());
    }
}
