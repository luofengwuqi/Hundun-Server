package com.hundun.server.about.dto;

import java.util.List;

/** GET /api/about 的 data：三段内容，只含 visible 项。 */
public record AboutBundle(
        List<AboutItemView> honors,
        List<AboutItemView> works,
        List<AboutItemView> socials
) {
}
