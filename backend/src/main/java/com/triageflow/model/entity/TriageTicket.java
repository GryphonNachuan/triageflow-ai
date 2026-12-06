package com.triageflow.model.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.triageflow.common.PgJsonbTypeHandler;
import lombok.Data;

import java.time.OffsetDateTime;

@Data
@TableName(value = "triage_ticket", autoResultMap = true)
public class TriageTicket {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String ticketNo;

    private String customerIssue;

    private String rawLogSummary;

    private Integer piiMaskedCount;

    @TableField(typeHandler = PgJsonbTypeHandler.class)
    private String extractedTraceIds;

    @TableField(typeHandler = PgJsonbTypeHandler.class)
    private String matchedKbDocs;

    @TableField(typeHandler = PgJsonbTypeHandler.class)
    private String rdBriefJson;

    private String customerEmailEn;

    private String emailTone;

    private String feedbackStatus;

    private Boolean promotedToKb;

    private String createdBy;

    private OffsetDateTime createdAt;
}
