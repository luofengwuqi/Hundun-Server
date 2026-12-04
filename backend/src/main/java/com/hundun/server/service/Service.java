package com.hundun.server.service;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

@Data
@TableName("services")
public class Service {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** A1/S1/O1/O2/F1/F2 */
    private String code;

    /** A/S/O/F */
    private String category;

    private String name;

    private String description;

    /** 跳转地址；以 / 开头为站内路由，否则为外链 */
    private String url;

    /** online/offline/preparing */
    private String status;

    private Integer sortOrder;
}
