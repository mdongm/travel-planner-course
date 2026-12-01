package com.travel.model;

/** 城市交通方式（对应表 t_transport） */
public class Transport {

    private Long id;
    private Long cityId;
    /** 地铁 / 公交 / 打车 / 步行 */
    private String type;
    private String name;
    private String priceDesc;
    /** 平均速度 km/h，用来估算两点间通勤时间 */
    private Integer avgSpeed;
    private Integer status;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCityId() { return cityId; }
    public void setCityId(Long cityId) { this.cityId = cityId; }
    public String getType() { return type; }
    public void setType(String type) { this.type = type; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getPriceDesc() { return priceDesc; }
    public void setPriceDesc(String priceDesc) { this.priceDesc = priceDesc; }
    public Integer getAvgSpeed() { return avgSpeed; }
    public void setAvgSpeed(Integer avgSpeed) { this.avgSpeed = avgSpeed; }
    public Integer getStatus() { return status; }
    public void setStatus(Integer status) { this.status = status; }
}
