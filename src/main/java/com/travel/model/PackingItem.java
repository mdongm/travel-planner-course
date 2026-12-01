package com.travel.model;

/** 打包清单条目（对应表 t_packing_item） */
public class PackingItem {

    private Long id;
    private Long planId;
    private Long userId;
    /** 证件 / 衣物 / 电子设备 / 药品 / 洗漱 / 杂物 */
    private String category;
    private String name;
    private Integer checked;
    private Integer sortNo;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getPlanId() { return planId; }
    public void setPlanId(Long planId) { this.planId = planId; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public Integer getChecked() { return checked; }
    public void setChecked(Integer checked) { this.checked = checked; }
    public Integer getSortNo() { return sortNo; }
    public void setSortNo(Integer sortNo) { this.sortNo = sortNo; }
}
