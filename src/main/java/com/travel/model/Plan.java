package com.travel.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/** 行程方案（对应表 t_plan） */
public class Plan {

    private Long id;
    private Long userId;
    private String title;
    private String fromCity;   // 出发地，用户自己填
    private Long cityId;
    private LocalDate startDate;
    private Integer days;
    private Integer people;
    private BigDecimal budgetTotal;
    private BigDecimal budgetTicket;
    private BigDecimal budgetFood;
    private BigDecimal budgetHotel;
    private BigDecimal budgetTransport;
    private String pace;
    private String tags;
    /** DRAFT 草稿 / CONFIRMED 已确定 */
    private String status;
    private Integer isTemplate;
    /** AI 自动生成 / MANUAL 手工 */
    private String source;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    // ---- 下面几个字段不存库，只是查询时顺手带出来给前端用 ----
    /** 城市名称 */
    private String cityName;
    /** 生成时间（秒） */
    private Long generateMillis;
    /** 生成依据说明 */
    private String reason;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getFromCity() { return fromCity; }
    public void setFromCity(String fromCity) { this.fromCity = fromCity; }
    public Long getCityId() { return cityId; }
    public void setCityId(Long cityId) { this.cityId = cityId; }
    public LocalDate getStartDate() { return startDate; }
    public void setStartDate(LocalDate startDate) { this.startDate = startDate; }
    public Integer getDays() { return days; }
    public void setDays(Integer days) { this.days = days; }
    public Integer getPeople() { return people; }
    public void setPeople(Integer people) { this.people = people; }
    public BigDecimal getBudgetTotal() { return budgetTotal; }
    public void setBudgetTotal(BigDecimal budgetTotal) { this.budgetTotal = budgetTotal; }
    public BigDecimal getBudgetTicket() { return budgetTicket; }
    public void setBudgetTicket(BigDecimal budgetTicket) { this.budgetTicket = budgetTicket; }
    public BigDecimal getBudgetFood() { return budgetFood; }
    public void setBudgetFood(BigDecimal budgetFood) { this.budgetFood = budgetFood; }
    public BigDecimal getBudgetHotel() { return budgetHotel; }
    public void setBudgetHotel(BigDecimal budgetHotel) { this.budgetHotel = budgetHotel; }
    public BigDecimal getBudgetTransport() { return budgetTransport; }
    public void setBudgetTransport(BigDecimal budgetTransport) { this.budgetTransport = budgetTransport; }
    public String getPace() { return pace; }
    public void setPace(String pace) { this.pace = pace; }
    public String getTags() { return tags; }
    public void setTags(String tags) { this.tags = tags; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Integer getIsTemplate() { return isTemplate; }
    public void setIsTemplate(Integer isTemplate) { this.isTemplate = isTemplate; }
    public String getSource() { return source; }
    public void setSource(String source) { this.source = source; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
    public String getCityName() { return cityName; }
    public void setCityName(String cityName) { this.cityName = cityName; }
    public Long getGenerateMillis() { return generateMillis; }
    public void setGenerateMillis(Long generateMillis) { this.generateMillis = generateMillis; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
