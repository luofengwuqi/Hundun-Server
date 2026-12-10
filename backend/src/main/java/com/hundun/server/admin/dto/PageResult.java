package com.hundun.server.admin.dto;

import java.util.List;

/** 分页结果。items + 总数 + 当前页参数，前端不用再算。 */
public record PageResult<T>(List<T> items, long total, int page, int size) {
}
