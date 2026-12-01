package com.travel.model;

import java.time.LocalDateTime;

/** 打包模板（对应表 t_packing_template） */
public class PackingTemplate {

    private Long id;
    private Long userId;
    private String name;
    /** 条目 JSON，例如 [{"category":"证件","name":"身份证"}] */
    private String itemsJson;
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getItemsJson() { return itemsJson; }
    public void setItemsJson(String itemsJson) { this.itemsJson = itemsJson; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
