package com.hundun.server.auth.dto;

import com.hundun.server.user.dto.UserResponse;

/** 登录 / 注册成功返回：会话 token + 用户信息。 */
public record AuthResponse(String token, UserResponse user) {
}
