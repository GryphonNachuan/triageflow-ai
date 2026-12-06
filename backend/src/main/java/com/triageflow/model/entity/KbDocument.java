package com.triageflow.model.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.OffsetDateTime;

@Data
@TableName("kb_document")
public class KbDocument {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String title;

    private String category;

    private String tags;

    private String contentMd;

    private Integer chunkCount;

    private Long sourceTicketId;

    private String createdBy;

    private OffsetDateTime createdAt;

    private OffsetDateTime updatedAt;
}
