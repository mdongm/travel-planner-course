package com.travel.service;

import com.travel.common.BizException;
import com.travel.dao.PlanDao;
import com.travel.dao.PlanItemDao;
import com.travel.model.Plan;
import com.travel.model.PlanItem;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 地图与路线可视化（模块 8）。
 *
 * <p>课程设计里不接真实地图 SDK（需要申请 key、还有额度限制），而是：</p>
 * <ul>
 *   <li>把每天的景点按顺序整理成经纬度点；</li>
 *   <li>相邻两点算直线距离，按步行 4km/h、公交 15km/h 估算时间；</li>
 *   <li>前端用一张简化的坐标系画板（SVG）把这些点连起来，够直观，也能答辩演示。</li>
 * </ul>
 *
 * <p>如果以后要接高德/百度地图，只要把 {@link #route} 返回的 points 换成地图 SDK 的标记点即可，
 * 接口结构不用改。</p>
 */
@Service
public class MapService {

    private final PlanDao planDao;
    private final PlanItemDao planItemDao;
    private final com.travel.dao.CityDao cityDao;

    public MapService(PlanDao planDao, PlanItemDao planItemDao, com.travel.dao.CityDao cityDao) {
        this.planDao = planDao;
        this.planItemDao = planItemDao;
        this.cityDao = cityDao;
    }

    /** 返回按天组织的点位和连线 */
    public Map<String, Object> route(Long planId) {
        Plan plan = planDao.findById(planId);
        if (plan == null) {
            throw new BizException("行程不存在");
        }
        List<PlanItem> items = planItemDao.listByPlan(planId);
        Map<Integer, List<Map<String, Object>>> byDay = new LinkedHashMap<>();
        Map<Integer, List<Map<String, Object>>> linesByDay = new LinkedHashMap<>();

        for (PlanItem it : items) {
            if (it.getLat() == null || it.getLng() == null) {
                continue;
            }
            Map<String, Object> point = new LinkedHashMap<>();
            point.put("name", it.getSpotName());
            point.put("lat", it.getLat());
            point.put("lng", it.getLng());
            point.put("time", it.getStartTime());
            point.put("seq", it.getSeq());
            byDay.computeIfAbsent(it.getDayIndex(), k -> new ArrayList<>()).add(point);
        }

        for (Map.Entry<Integer, List<Map<String, Object>>> e : byDay.entrySet()) {
            List<Map<String, Object>> pts = e.getValue();
            pts.sort((a, b) -> Integer.compare((int) a.get("seq"), (int) b.get("seq")));
            List<Map<String, Object>> lines = new ArrayList<>();
            for (int i = 1; i < pts.size(); i++) {
                Map<String, Object> a = pts.get(i - 1);
                Map<String, Object> b = pts.get(i);
                double km = distance((double) a.get("lat"), (double) a.get("lng"),
                        (double) b.get("lat"), (double) b.get("lng"));
                String mode = km > 1.0 ? "公交" : "步行";
                int minutes = (int) Math.max(5, Math.round(km / ("公交".equals(mode) ? 15.0 : 4.0) * 60));
                Map<String, Object> line = new LinkedHashMap<>();
                line.put("from", a.get("name"));
                line.put("to", b.get("name"));
                line.put("km", Math.round(km * 10) / 10.0);
                line.put("mode", mode);
                line.put("minutes", minutes);
                lines.add(line);
            }
            linesByDay.put(e.getKey(), lines);
        }

        // 整个行程的坐标范围，前端拿它把点铺到画布上
        double minLat = Double.MAX_VALUE, maxLat = -Double.MAX_VALUE;
        double minLng = Double.MAX_VALUE, maxLng = -Double.MAX_VALUE;
        for (List<Map<String, Object>> pts : byDay.values()) {
            for (Map<String, Object> p : pts) {
                minLat = Math.min(minLat, (double) p.get("lat"));
                maxLat = Math.max(maxLat, (double) p.get("lat"));
                minLng = Math.min(minLng, (double) p.get("lng"));
                maxLng = Math.max(maxLng, (double) p.get("lng"));
            }
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("plan", plan);
        out.put("pointsByDay", byDay);
        out.put("linesByDay", linesByDay);

        // 住宿区域也标出来：任务书要求「在地图上标注行程景点与住宿位置」
        List<Map<String, Object>> hotels = new ArrayList<>();
        if (plan.getCityId() != null) {
            for (com.travel.model.HotelZone h : cityDao.listHotels(plan.getCityId())) {
                if (h.getLat() == null || h.getLng() == null) {
                    continue;
                }
                Map<String, Object> one = new LinkedHashMap<>();
                one.put("name", h.getName());
                one.put("lat", h.getLat());
                one.put("lng", h.getLng());
                one.put("priceRange", h.getPriceLevel());
                one.put("area", h.getIntro());
                hotels.add(one);
                minLat = Math.min(minLat, h.getLat());
                maxLat = Math.max(maxLat, h.getLat());
                minLng = Math.min(minLng, h.getLng());
                maxLng = Math.max(maxLng, h.getLng());
            }
        }
        out.put("hotels", hotels);

        Map<String, Object> bounds = new LinkedHashMap<>();
        bounds.put("minLat", minLat == Double.MAX_VALUE ? 0 : minLat);
        bounds.put("maxLat", maxLat == -Double.MAX_VALUE ? 0 : maxLat);
        bounds.put("minLng", minLng == Double.MAX_VALUE ? 0 : minLng);
        bounds.put("maxLng", maxLng == -Double.MAX_VALUE ? 0 : maxLng);
        out.put("bounds", bounds);
        out.put("mapProvider", "SVG 简图（未接真实地图 SDK）");
        return out;
    }

    private static double distance(double lat1, double lng1, double lat2, double lng2) {
        double r = 6371.0;
        double dLat = Math.toRadians(lat2 - lat1);
        double dLng = Math.toRadians(lng2 - lng1);
        double h = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLng / 2) * Math.sin(dLng / 2);
        return 2 * r * Math.asin(Math.sqrt(h));
    }
}
