package com.travel.model;

import java.time.LocalDateTime;

/** 内容审核记录（对应表 t_audit_record），模块10 用 */
public class AuditRecord {

    private Long id;
    /** COMMENT / PLAN / FEEDBACK */
    private String targetType;
    private Long targetId;
    private String content;
    private String reason;
    /** PENDING / PASSED / REJECTED */
    private String status;
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getTargetType() { return targetType; }
    public void setTargetType(String targetType) { this.targetType = targetType; }
    public Long getTargetId() { return targetId; }
    public void setTargetId(Long targetId) { this.targetId = targetId; }
    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
