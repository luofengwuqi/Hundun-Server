package com.hundun.server.admin.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UserProfileRequest(
        @NotBlank(message = "用户名不能为空")
        @Size(max = 32, message = "用户名不能超过 32 个字符")
        String username,
        @NotBlank(message = "邮箱不能为空")
        @Email(message = "邮箱格式不正确")
        @Size(max = 128, message = "邮箱不能超过 128 个字符")
        String email,
        @Size(max = 20, message = "手机号不能超过 20 个字符")
        String phone,
        @Size(min = 6, max = 20, message = "密码长度需在 6–20 之间")
        String password
) {
}
