package com.travel.service;

import com.travel.common.BizException;
import com.travel.dao.CityDao;
import com.travel.dao.PlanDao;
import com.travel.dao.PlanItemDao;
import com.travel.dao.SpotDao;
import com.travel.model.City;
import com.travel.model.FoodShop;
import com.travel.model.Plan;
import com.travel.model.PlanItem;
import com.travel.model.Spot;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 美食清单与出行贴士（模块 5）。
 *
 * <p>美食清单的来源很朴素：把行程里每天去过的景点拿出来，算出每个景点的坐标，
 * 再从该城市的美食店里找「离景点最近」的几家，按距离排序。没有真实评价数据，
 * 所以不做「推荐指数」这种编不出来的东西。</p>
 *
 * <p>出行贴士里的天气部分：没有接真实天气接口时会明确标注「演示数据」。</p>
 */
@Service
public class FoodService {

    private final PlanDao planDao;
    private final PlanItemDao planItemDao;
    private final SpotDao spotDao;
    private final CityDao cityDao;
    private final WeatherClient weatherClient;
    private final com.travel.dao.AdminDao adminDao;

    public FoodService(PlanDao planDao, PlanItemDao planItemDao, SpotDao spotDao,
                       CityDao cityDao, WeatherClient weatherClient,
                       com.travel.dao.AdminDao adminDao) {
        this.planDao = planDao;
        this.planItemDao = planItemDao;
        this.spotDao = spotDao;
        this.cityDao = cityDao;
        this.weatherClient = weatherClient;
        this.adminDao = adminDao;
    }

    /** 按行程生成美食清单：每天列出「去玩的地方」附近 2 家店 */
    public Map<String, Object> foodList(Long planId) {
        Plan plan = planDao.findById(planId);
        if (plan == null) {
            throw new BizException("行程不存在");
        }
        List<FoodShop> shops = spotDao.listFoods(plan.getCityId());
        List<PlanItem> items = planItemDao.listByPlan(planId);

        Map<Integer, List<Map<String, Object>>> byDay = new LinkedHashMap<>();
        for (PlanItem it : items) {
            if (it.getLat() == null || it.getLng() == null) {
                continue;
            }
            List<Map<String, Object>> dayList = byDay.computeIfAbsent(it.getDayIndex(), k -> new ArrayList<>());
            if (dayList.size() >= 4) {
                continue;   // 一天最多推 4 家，多了没意义
            }
            // 按「离这个景点的距离」排序，取最近的两家，且当天不重复推荐同一家
            List<FoodShop> sorted = new ArrayList<>(shops);
            final Double lat = it.getLat();
            final Double lng = it.getLng();
            sorted.sort((a, b) -> Double.compare(distance(lat, lng, a.getLat(), a.getLng()),
                    distance(lat, lng, b.getLat(), b.getLng())));
            int added = 0;
            for (FoodShop f : sorted) {
                if (added >= 2) {
                    break;
                }
                boolean used = false;
                for (Map<String, Object> exist : dayList) {
                    if (((FoodShop) exist.get("shop")).getId().equals(f.getId())) {
                        used = true;
                        break;
                    }
                }
                if (used) {
                    continue;
                }
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("shop", f);
                m.put("nearSpot", it.getSpotName());
                m.put("distanceKm", Math.round(distance(lat, lng, f.getLat(), f.getLng()) * 10) / 10.0);
                dayList.add(m);
                added++;
            }
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("plan", plan);
        out.put("byDay", byDay);
        out.put("demoData", true);   // 演示数据标记，页面上会显示提示条
        return out;
    }

    /**
     * 出行贴士。天气用演示数据（条件里有 app.weather.mode 可以看出来是否接了真实接口），
     * 其它都是根据行程本身能算出来的事实。
     */
    public Map<String, Object> tips(Long planId) {
        Plan plan = planDao.findById(planId);
        if (plan == null) {
            throw new BizException("行程不存在");
        }
        List<PlanItem> items = planItemDao.listByPlan(planId);
        List<String> spotNames = new ArrayList<>();
        for (PlanItem it : items) {
            if (it.getSpotId() != null && it.getSpotName() != null) {
                spotNames.add(it.getSpotName());
            }
        }
        Map<String, Object> out = new LinkedHashMap<>();
        // 先试真实天气（Open-Meteo，不需要 key）；拿不到就回退演示数据并如实标注
        City city = plan.getCityId() == null ? null : cityDao.findById(plan.getCityId());
        Map<String, Object> real = city == null ? null
                : weatherClient.forecast(city.getName(), city.getLat(), city.getLng(),
                plan.getDays() == null ? 1 : plan.getDays());
        if (real != null) {
            out.put("weather", real.get("text"));
            out.put("weatherReal", true);
            out.put("weatherDays", real.get("days"));
            out.put("weatherSource", real.get("source"));
        } else {
            out.put("weather", "演示数据：晴到多云，白天 22~28℃，早晚偏凉，建议带一件薄外套");
            out.put("weatherReal", false);
            out.put("weatherSource", "未取到真实天气，这一行是演示数据");
        }
        out.put("clothes", "舒适运动鞋 + 薄外套；" + (spotNames.size() > 6 ? "景点较多，别穿新鞋" : "行程不紧，正常轻便出行"));
        out.put("transportCard", "当地公共交通可用交通联合卡或手机 NFC 刷码；地铁站可办单程票");
        out.put("ticketBooking", "热门景点建议提前 1 天在官方公众号或小程序预约，节假日需更早");
        out.put("customs", "进入寺庙、展馆请勿大声喧哗；拍照前先看是否允许闪光灯");
        out.put("safety", "随身财物看好；独自出行把当日行程分享给家人（本平台可生成分享链接）");
        out.put("spots", spotNames);
        // 管理员可以在后台配一条公告，填了才显示
        try {
            com.travel.model.ApiConfig notice = adminDao.findConfig("tips.notice");
            out.put("notice", notice == null ? "" : (notice.getConfigValue() == null ? "" : notice.getConfigValue()));
        } catch (Exception e) {
            out.put("notice", "");
        }
        return out;
    }

    /** 附近美食搜索，给页面上的「换一家」按钮用 */
    public List<Map<String, Object>> nearby(Long cityId, double lat, double lng, int limit) {
        List<FoodShop> shops = spotDao.listFoods(cityId);
        List<Map<String, Object>> list = new ArrayList<>();
        for (FoodShop f : shops) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("shop", f);
            m.put("distanceKm", Math.round(distance(lat, lng, f.getLat(), f.getLng()) * 10) / 10.0);
            list.add(m);
        }
        list.sort((a, b) -> Double.compare((double) a.get("distanceKm"), (double) b.get("distanceKm")));
        return list.size() > limit ? list.subList(0, limit) : list;
    }

    private static double distance(Double lat1, Double lng1, Double lat2, Double lng2) {
        if (lat1 == null || lng1 == null || lat2 == null || lng2 == null) {
            return 1.0;
        }
        double r = 6371.0;
        double dLat = Math.toRadians(lat2 - lat1);
        double dLng = Math.toRadians(lng2 - lng1);
        double h = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLng / 2) * Math.sin(dLng / 2);
        return 2 * r * Math.asin(Math.sqrt(h));
    }
}
