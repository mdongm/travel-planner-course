package com.travel.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 景点（对应表 t_spot）
 */
public class Spot {

    private Long id;
    private Long cityId;
    private String name;
    private String intro;
    /** 开放时间，如 08:00-17:30 */
    private String openTime;
    private BigDecimal ticketPrice;
    /** 建议游玩时长（分钟） */
    private Integer suggestMinutes;
    private BigDecimal perCapita;
    private String tags;
    private String season;
    private String crowd;
    private Double lat;
    private Double lng;
    private String img;
    private Integer sortNo;
    private Integer status;
    private LocalDateTime createdAt;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getCityId() {
        return cityId;
    }

    public void setCityId(Long cityId) {
        this.cityId = cityId;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getIntro() {
        return intro;
    }

    public void setIntro(String intro) {
        this.intro = intro;
    }

    public String getOpenTime() {
        return openTime;
    }

    public void setOpenTime(String openTime) {
        this.openTime = openTime;
    }

    public BigDecimal getTicketPrice() {
        return ticketPrice;
    }

    public void setTicketPrice(BigDecimal ticketPrice) {
        this.ticketPrice = ticketPrice;
    }

    public Integer getSuggestMinutes() {
        return suggestMinutes;
    }

    public void setSuggestMinutes(Integer suggestMinutes) {
        this.suggestMinutes = suggestMinutes;
    }

    public BigDecimal getPerCapita() {
        return perCapita;
    }

    public void setPerCapita(BigDecimal perCapita) {
        this.perCapita = perCapita;
    }

    public String getTags() {
        return tags;
    }

    public void setTags(String tags) {
        this.tags = tags;
    }

    public String getSeason() {
        return season;
    }

    public void setSeason(String season) {
        this.season = season;
    }

    public String getCrowd() {
        return crowd;
    }

    public void setCrowd(String crowd) {
        this.crowd = crowd;
    }

    public Double getLat() {
        return lat;
    }

    public void setLat(Double lat) {
        this.lat = lat;
    }

    public Double getLng() {
        return lng;
    }

    public void setLng(Double lng) {
        this.lng = lng;
    }

    public String getImg() {
        return img;
    }

    public void setImg(String img) {
        this.img = img;
    }

    public Integer getSortNo() {
        return sortNo;
    }

    public void setSortNo(Integer sortNo) {
        this.sortNo = sortNo;
    }

    public Integer getStatus() {
        return status;
    }

    public void setStatus(Integer status) {
        this.status = status;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
