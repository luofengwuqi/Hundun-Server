package com.hundun.server.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** 邮箱验证码登录。 */
public record EmailCodeLoginRequest(

        @NotBlank(message = "邮箱不能为空")
        @Email(message = "邮箱格式不正确")
        @Size(max = 128, message = "邮箱过长")
        String email,

        @NotBlank(message = "验证码不能为空")
        @Size(max = 16, message = "验证码过长")
        String code
) {
}
