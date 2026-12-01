package com.travel.service;

import com.travel.dao.PlanDao;
import com.travel.dao.SpotDao;
import com.travel.dao.StatsDao;
import com.travel.dao.UserDao;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 数据统计与内容运营（模块 9）。
 * 只算数据库里真实存在的数字，不做估算和编造。
 */
@Service
public class StatsService {

    private final UserDao userDao;
    private final PlanDao planDao;
    private final SpotDao spotDao;
    private final StatsDao statsDao;
    private final com.travel.dao.AdminDao adminDao;

    public StatsService(UserDao userDao, PlanDao planDao, SpotDao spotDao, StatsDao statsDao,
                        com.travel.dao.AdminDao adminDao) {
        this.userDao = userDao;
        this.planDao = planDao;
        this.spotDao = spotDao;
        this.statsDao = statsDao;
        this.adminDao = adminDao;
    }

    /** 看板顶部四个数字 */
    public Map<String, Object> overview() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("userCount", userDao.countAll());
        m.put("planCount", planDao.countAll());
        m.put("spotCount", spotDao.countAll());
        m.put("foodCount", spotDao.countFood());
        m.put("favoriteCount", statsDao.countEvent("FAVORITE"));
        m.put("feedbackCount", statsDao.countFeedback());
        m.put("avgRating", Math.round(statsDao.avgRating() * 10) / 10.0);
        m.put("generateCount", statsDao.countEvent("GENERATE"));
        // 采纳率：生成出来的方案里，有分享记录或有版本记录的比例（任务书模块 9 要的"采纳率"）
        long plans = planDao.countAll();
        m.put("adoptedCount", statsDao.countAdoptedPlans());
        m.put("adoptRate", plans == 0 ? 0 : Math.round(statsDao.countAdoptedPlans() * 100.0 / plans));
        // 清单使用情况（模块 9）：一共多少条打包项、勾掉了多少
        long packTotal = statsDao.countPackingTotal();
        long packChecked = statsDao.countPackingChecked();
        m.put("packingTotal", packTotal);
        m.put("packingChecked", packChecked);
        m.put("packingRate", packTotal == 0 ? 0 : Math.round(packChecked * 100.0 / packTotal));
        m.put("packingTemplates", statsDao.countPackingTemplates());
        return m;
    }

    /** 图表数据：热门目的地、偏好分布、每日方案数 */
    public Map<String, Object> charts() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("hotCities", statsDao.hotCities(5));
        m.put("preference", splitPreference(statsDao.preferenceDistribution()));
        m.put("dailyPlans", statsDao.dailyPlans());
        return m;
    }

    /**
     * 数据库里偏好是「自然风光,美食」这种字符串，这里把每个标签拆出来分别计数，
     * 前端画饼图用。
     */
    private List<Map<String, Object>> splitPreference(List<Map<String, Object>> rows) {
        Map<String, Integer> counter = new LinkedHashMap<>();
        for (Map<String, Object> row : rows) {
            String tags = String.valueOf(row.get("tags"));
            int cnt = ((Number) row.get("cnt")).intValue();
            for (String t : tags.split("[,，\\s]+")) {
                if (!t.isBlank()) {
                    counter.merge(t.trim(), cnt, Integer::sum);
                }
            }
        }
        List<Map<String, Object>> list = new ArrayList<>();
        for (Map.Entry<String, Integer> e : counter.entrySet()) {
            Map<String, Object> one = new LinkedHashMap<>();
            one.put("name", e.getKey());
            one.put("value", e.getValue());
            list.add(one);
        }
        list.sort((a, b) -> Integer.compare((int) b.get("value"), (int) a.get("value")));
        return list;
    }

    /** 记录一次事件（生成、收藏、分享等），被别处调用 */
    public void record(String type, Long targetId, Long userId) {
        statsDao.insertEvent(type, targetId, userId);
    }

    // ---------------- 行程评价（模块 9） ----------------

    /** 提交一条评价：1~5 星 + 一段话。同一个用户对同一个行程重复提交就追加一条，不覆盖。 */
    public void submitFeedback(Long planId, Long userId, Integer rating, String content) {
        if (rating == null || rating < 1 || rating > 5) {
            throw new com.travel.common.BizException("评分请选 1 到 5 星");
        }
        if (content != null && content.length() > 500) {
            throw new com.travel.common.BizException("评价内容太长了，最多 500 字");
        }
        com.travel.model.Feedback f = new com.travel.model.Feedback();
        f.setPlanId(planId);
        f.setUserId(userId);
        f.setRating(rating);
        f.setContent(content == null ? "" : content.trim());
        statsDao.insertFeedback(f);
        // 评价是原样存的（页面上用 textContent 渲染），但凡里面有脚本的样子，
        // 就丢一条到「内容审核」里让管理员看一眼，别等出事才发现。
        if (content != null && com.travel.common.XssUtil.hasScript(content)) {
            adminDao.insertAudit("FEEDBACK", planId, content,
                    "评价里含有疑似脚本内容，页面显示时已转义，但建议人工确认");
        }
    }

    public java.util.List<java.util.Map<String, Object>> feedbackOfPlan(Long planId) {
        return statsDao.listFeedbackByPlan(planId);
    }

    public java.util.List<java.util.Map<String, Object>> allFeedback(int limit) {
        return statsDao.listFeedbackAll(limit);
    }
}
