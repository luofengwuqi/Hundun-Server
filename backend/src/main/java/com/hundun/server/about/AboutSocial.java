package com.hundun.server.about;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 关于屏：外链图标。 */
@Data
@TableName("about_socials")
public class AboutSocial {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String title;

    private String alt;

    private String iconUrl;

    private String href;

    private Integer sortOrder;

    /** 1 显示，0 隐藏 */
    private Integer visible;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}
