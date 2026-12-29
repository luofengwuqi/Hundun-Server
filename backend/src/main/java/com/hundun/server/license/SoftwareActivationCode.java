package com.hundun.server.license;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@TableName("software_activation_codes")
class SoftwareActivationCode {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String code;
    private boolean enabled;
    private String device;
    private long createdAt;
    private Long boundAt;
}
