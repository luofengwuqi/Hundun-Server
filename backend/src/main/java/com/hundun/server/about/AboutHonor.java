package com.hundun.server.about;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 关于屏：荣誉条目。 */
@Data
@TableName("about_honors")
public class AboutHonor {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String year;

    private String text;

    private Integer sortOrder;

    /** 1 显示，0 隐藏 */
    private Integer visible;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}
