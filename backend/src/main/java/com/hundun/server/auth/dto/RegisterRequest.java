package com.hundun.server.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 注册请求。邀请码选填：不填则注册为 GUEST（IMPLEMENTATION §7）；手机号选填，只用于手机号登录。
 */
public record RegisterRequest(

        @NotBlank(message = "用户名不能为空")
        @Size(min = 1, max = 32, message = "用户名长度需在 1–32 之间")
        String username,

        @NotBlank(message = "邮箱不能为空")
        @Email(message = "邮箱格式不正确")
        @Size(max = 128, message = "邮箱过长")
        String email,

        @NotBlank(message = "密码不能为空")
        @Size(min = 6, max = 20, message = "密码长度需在 6–20 之间")
        String password,

        @Size(max = 20, message = "手机号过长")
        String phone,

        @Size(max = 32, message = "邀请码过长")
        String inviteCode
) {
}
