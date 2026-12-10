package com.hundun.server.admin.dto;

/**
 * 管理页里"服务"这一列的可选值。带上是否属于 A 类，前端据此提示风险。
 */
public record ServiceOption(long id, String code, String category, String name, String status) {
}
