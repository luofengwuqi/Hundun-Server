package com.hundun.server.service;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

@Data
@TableName("service_grants")
public class ServiceGrant {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long userId;

    private Long serviceId;

    /** 1 单独开通, 0 单独关闭 */
    private Integer allow;
}
