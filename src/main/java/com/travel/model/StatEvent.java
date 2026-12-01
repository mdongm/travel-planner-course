package com.travel.model;

import java.time.LocalDateTime;

/** 统计事件（对应表 t_stat_event） */
public class StatEvent {

    private Long id;
    /** VIEW_SPOT / GEN_PLAN / SAVE_CLEAN / FEEDBACK */
    private String eventType;
    private Long targetId;
    private Long userId;
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getEventType() { return eventType; }
    public void setEventType(String eventType) { this.eventType = eventType; }
    public Long getTargetId() { return targetId; }
    public void setTargetId(Long targetId) { this.targetId = targetId; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
