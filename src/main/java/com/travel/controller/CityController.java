package com.travel.controller;

import com.travel.common.BizException;
import com.travel.common.Result;
import com.travel.dao.CityDao;
import com.travel.dao.SpotDao;
import com.travel.model.City;
import com.travel.model.FoodShop;
import com.travel.model.HotelZone;
import com.travel.model.Spot;
import com.travel.model.Transport;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 目的地与资源查询（模块 2）。
 * 这些都是只读接口，不用登录也能看——游客应该能先逛再决定注册。
 */
@RestController
@RequestMapping("/api")
public class CityController {

    private final CityDao cityDao;
    private final SpotDao spotDao;

    public CityController(CityDao cityDao, SpotDao spotDao) {
        this.cityDao = cityDao;
        this.spotDao = spotDao;
    }

    @GetMapping("/cities")
    public Result<List<City>> cities() {
        return Result.ok(cityDao.listOnline());
    }

    @GetMapping("/cities/{id}")
    public Result<Map<String, Object>> city(@PathVariable Long id) {
        City c = cityDao.findById(id);
        if (c == null) {
            throw new BizException("城市不存在");
        }
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("city", c);
        data.put("hotels", cityDao.listHotels(id));
        data.put("transports", cityDao.listTransports(id));
        data.put("spotCount", spotDao.listOnline(id, null, null).size());
        return Result.ok(data);
    }

    /** 景点列表，支持关键词和标签筛选（模块 2 的「标签检索」） */
    @GetMapping("/cities/{id}/spots")
    public Result<List<Spot>> spots(@PathVariable Long id,
                                    @RequestParam(required = false) String keyword,
                                    @RequestParam(required = false) String tag) {
        return Result.ok(spotDao.listOnline(id, keyword, tag));
    }

    @GetMapping("/spots/{id}")
    public Result<Spot> spot(@PathVariable Long id) {
        Spot s = spotDao.findById(id);
        if (s == null) {
            throw new BizException("景点不存在");
        }
        return Result.ok(s);
    }

    @GetMapping("/cities/{id}/foods")
    public Result<List<FoodShop>> foods(@PathVariable Long id) {
        return Result.ok(spotDao.listFoods(id));
    }

    @GetMapping("/cities/{id}/hotels")
    public Result<List<HotelZone>> hotels(@PathVariable Long id) {
        return Result.ok(cityDao.listHotels(id));
    }

    @GetMapping("/cities/{id}/transports")
    public Result<List<Transport>> transports(@PathVariable Long id) {
        return Result.ok(cityDao.listTransports(id));
    }

    /**
     * 景点周边推荐（模块 8）：同一个城市里、离这个景点最近的几个，排除它自己。
     * 距离是直线估算，够说明「顺路还能去哪儿」。
     */
    @GetMapping("/spots/{id}/nearby")
    public Result<List<Map<String, Object>>> nearbySpot(@PathVariable Long id,
                                                        @RequestParam(defaultValue = "5") int limit) {
        Spot self = spotDao.findById(id);
        if (self == null) {
            throw new BizException("景点不存在");
        }
        List<Spot> sameCity = spotDao.listOnline(self.getCityId(), null, null);
        List<Map<String, Object>> out = new java.util.ArrayList<>();
        java.util.List<Spot> others = new java.util.ArrayList<>();
        for (Spot s : sameCity) {
            if (!s.getId().equals(id)) {
                others.add(s);
            }
        }
        others.sort((a, b) -> Double.compare(distanceKm(self, a), distanceKm(self, b)));
        for (int i = 0; i < others.size() && i < limit; i++) {
            Spot s = others.get(i);
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", s.getId());
            row.put("name", s.getName());
            row.put("tags", s.getTags());
            row.put("ticketPrice", s.getTicketPrice());
            row.put("suggestMinutes", s.getSuggestMinutes());
            row.put("distanceKm", Math.round(distanceKm(self, s) * 10) / 10.0);
            out.add(row);
        }
        return Result.ok(out);
    }

    /** 两点直线距离（公里），没有坐标就返回一个很大的数排到最后 */
    private static double distanceKm(Spot a, Spot b) {
        if (a.getLat() == null || a.getLng() == null || b.getLat() == null || b.getLng() == null) {
            return 9999;
        }
        double r = 6371.0;
        double dLat = Math.toRadians(b.getLat() - a.getLat());
        double dLng = Math.toRadians(b.getLng() - a.getLng());
        double h = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(a.getLat())) * Math.cos(Math.toRadians(b.getLat()))
                * Math.sin(dLng / 2) * Math.sin(dLng / 2);
        return 2 * r * Math.asin(Math.sqrt(h));
    }
}
