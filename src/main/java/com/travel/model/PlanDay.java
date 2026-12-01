package com.travel.model;

import java.time.LocalDate;

/** 行程每日（对应表 t_plan_day） */
public class PlanDay {

    private Long id;
    private Long planId;
    /** 第几天，从 1 开始 */
    private Integer dayIndex;
    private LocalDate planDate;
    private String note;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getPlanId() { return planId; }
    public void setPlanId(Long planId) { this.planId = planId; }
    public Integer getDayIndex() { return dayIndex; }
    public void setDayIndex(Integer dayIndex) { this.dayIndex = dayIndex; }
    public LocalDate getPlanDate() { return planDate; }
    public void setPlanDate(LocalDate planDate) { this.planDate = planDate; }
    public String getNote() { return note; }
    public void setNote(String note) { this.note = note; }
}
