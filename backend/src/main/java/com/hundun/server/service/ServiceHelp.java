package com.hundun.server.service;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

@Data
@TableName("service_help")
public class ServiceHelp {

    @TableId(type = IdType.INPUT)
    private Long serviceId;

    private boolean enabled;

    private String fileName;

    @TableField(select = false)
    private String html;
}
