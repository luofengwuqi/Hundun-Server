package com.hundun.server.admin.dto;

import java.util.List;

/** 覆盖式设置身份：列表即最终结果，空列表会被拒绝。 */
public record IdentitiesRequest(List<String> identities) {
}
