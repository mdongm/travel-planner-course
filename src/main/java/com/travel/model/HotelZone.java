package com.travel.model;

import java.math.BigDecimal;

/** 住宿区域（对应表 t_hotel_zone） */
public class HotelZone {

    private Long id;
    private Long cityId;
    private String name;
    /** 经济 / 舒适 / 高档 */
    private String priceLevel;
    /** 人均每晚价格 */
    private BigDecimal avgPrice;
    private String intro;
    private Double lat;
    private Double lng;
    private Integer status;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCityId() { return cityId; }
    public void setCityId(Long cityId) { this.cityId = cityId; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getPriceLevel() { return priceLevel; }
    public void setPriceLevel(String priceLevel) { this.priceLevel = priceLevel; }
    public BigDecimal getAvgPrice() { return avgPrice; }
    public void setAvgPrice(BigDecimal avgPrice) { this.avgPrice = avgPrice; }
    public String getIntro() { return intro; }
    public void setIntro(String intro) { this.intro = intro; }
    public Double getLat() { return lat; }
    public void setLat(Double lat) { this.lat = lat; }
    public Double getLng() { return lng; }
    public void setLng(Double lng) { this.lng = lng; }
    public Integer getStatus() { return status; }
    public void setStatus(Integer status) { this.status = status; }
}
