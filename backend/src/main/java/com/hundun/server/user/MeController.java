package com.hundun.server.user;

import com.hundun.server.common.ApiResponse;
import com.hundun.server.common.CurrentUser;
import com.hundun.server.user.dto.UserResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 当前登录用户信息。 */
@RestController
@RequestMapping("/api")
public class MeController {

    @GetMapping("/me")
    public ApiResponse<UserResponse> me() {
        CurrentUser.Context context = CurrentUser.require();
        return ApiResponse.ok(new UserResponse(context.id(), context.username(), context.email(), context.phone(), context.identities()));
    }
}
