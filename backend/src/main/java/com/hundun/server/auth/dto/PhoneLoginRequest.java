package com.hundun.server.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** 手机号 + 密码登录。手机号只作为账号标识，不发短信。 */
public record PhoneLoginRequest(

        @NotBlank(message = "手机号不能为空")
        @Size(max = 20, message = "手机号过长")
        String phone,

        @NotBlank(message = "密码不能为空")
        @Size(max = 20, message = "密码过长")
        String password
) {
}
