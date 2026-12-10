package com.hundun.server.post;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 门厅第五屏的三类内容：公告 / 碎碎念 / 日志（F06）。 */
@Data
@TableName("posts")
public class Post {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** ANNOUNCEMENT / THOUGHT / LOG */
    private String type;

    /** 公告与日志必填；碎碎念必须为空（防止"隐形公告"） */
    private String title;

    private String content;

    private String coverUrl;

    /** 1 置顶；只对公告生效 */
    private Integer pinned;

    /** published / draft */
    private String status;

    private LocalDateTime publishedAt;

    private Long authorId;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}
