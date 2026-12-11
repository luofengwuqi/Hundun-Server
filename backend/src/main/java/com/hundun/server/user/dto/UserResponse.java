package com.hundun.server.user.dto;

import com.hundun.server.user.User;

import java.util.List;

/** 对外的用户信息，不含口令哈希等内部字段。 */
public record UserResponse(long id, String username, String email, String phone, List<String> identities) {

    public static UserResponse of(User user, List<String> identities) {
        return new UserResponse(user.getId(), user.getUsername(), user.getEmail(), user.getPhone(), identities);
    }
}
