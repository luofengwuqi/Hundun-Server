package com.hundun.server.about;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 关于屏：做过的事（作品）。 */
@Data
@TableName("about_works")
public class AboutWork {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String name;

    private String tag;

    private String href;

    private String description;

    private Integer sortOrder;

    /** 1 显示，0 隐藏 */
    private Integer visible;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}
