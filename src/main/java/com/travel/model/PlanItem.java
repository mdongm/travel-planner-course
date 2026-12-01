package com.travel.model;

/** 行程节点（对应表 t_plan_item）：某天的一个景点安排 */
public class PlanItem {

    private Long id;
    private Long planId;
    private Integer dayIndex;
    /** 当天内顺序，从 1 开始 */
    private Integer seq;
    private Long spotId;
    /** 09:00 */
    private String startTime;
    /** 11:30 */
    private String endTime;
    private Integer durationMinutes;
    /** 从上一个点过来的交通方式 */
    private String transportMode;
    private Integer transportMinutes;
    /** 1 表示锁定，重新生成时不改动 */
    private Integer locked;
    private String remark;

    // ---- 不存库，查询时关联出来给前端显示 ----
    private String spotName;
    private Double lat;
    private Double lng;
    private String tags;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getPlanId() { return planId; }
    public void setPlanId(Long planId) { this.planId = planId; }
    public Integer getDayIndex() { return dayIndex; }
    public void setDayIndex(Integer dayIndex) { this.dayIndex = dayIndex; }
    public Integer getSeq() { return seq; }
    public void setSeq(Integer seq) { this.seq = seq; }
    public Long getSpotId() { return spotId; }
    public void setSpotId(Long spotId) { this.spotId = spotId; }
    public String getStartTime() { return startTime; }
    public void setStartTime(String startTime) { this.startTime = startTime; }
    public String getEndTime() { return endTime; }
    public void setEndTime(String endTime) { this.endTime = endTime; }
    public Integer getDurationMinutes() { return durationMinutes; }
    public void setDurationMinutes(Integer durationMinutes) { this.durationMinutes = durationMinutes; }
    public String getTransportMode() { return transportMode; }
    public void setTransportMode(String transportMode) { this.transportMode = transportMode; }
    public Integer getTransportMinutes() { return transportMinutes; }
    public void setTransportMinutes(Integer transportMinutes) { this.transportMinutes = transportMinutes; }
    public Integer getLocked() { return locked; }
    public void setLocked(Integer locked) { this.locked = locked; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public String getSpotName() { return spotName; }
    public void setSpotName(String spotName) { this.spotName = spotName; }
    public Double getLat() { return lat; }
    public void setLat(Double lat) { this.lat = lat; }
    public Double getLng() { return lng; }
    public void setLng(Double lng) { this.lng = lng; }
    public String getTags() { return tags; }
    public void setTags(String tags) { this.tags = tags; }
}
