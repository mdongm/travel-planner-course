package com.travel.dao;

import com.travel.model.Favorite;
import com.travel.model.Feedback;
import com.travel.model.StatEvent;
import org.springframework.jdbc.core.BeanPropertyRowMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;

/**
 * 收藏、评价、统计事件，以及统计报表要用的聚合查询。
 */
@Repository
public class StatsDao {

    private static final RowMapper<Favorite> FAV_MAPPER = BeanPropertyRowMapper.newInstance(Favorite.class);
    private static final RowMapper<Feedback> FB_MAPPER = BeanPropertyRowMapper.newInstance(Feedback.class);
    private static final RowMapper<StatEvent> EVENT_MAPPER = BeanPropertyRowMapper.newInstance(StatEvent.class);

    private final JdbcTemplate jdbc;

    public StatsDao(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    // ---------------- 收藏 ----------------

    public void insertFavorite(Favorite f) {
        jdbc.update("insert into t_favorite(user_id,target_type,target_id) values(?,?,?)",
                f.getUserId(), f.getTargetType(), f.getTargetId());
    }

    public void deleteFavorite(Long userId, String type, Long targetId) {
        jdbc.update("delete from t_favorite where user_id=? and target_type=? and target_id=?", userId, type, targetId);
    }

    public boolean existsFavorite(Long userId, String type, Long targetId) {
        Long n = jdbc.queryForObject("select count(*) from t_favorite where user_id=? and target_type=? and target_id=?",
                Long.class, userId, type, targetId);
        return n != null && n > 0;
    }

    public List<Favorite> listFavorites(Long userId, String type) {
        if (type == null || type.isBlank()) {
            return jdbc.query("select * from t_favorite where user_id = ? order by id desc", FAV_MAPPER, userId);
        }
        return jdbc.query("select * from t_favorite where user_id = ? and target_type = ? order by id desc",
                FAV_MAPPER, userId, type);
    }

    // ---------------- 评价 ----------------

    public void insertFeedback(Feedback f) {
        jdbc.update("insert into t_feedback(plan_id,user_id,rating,content) values(?,?,?,?)",
                f.getPlanId(), f.getUserId(), f.getRating(), f.getContent());
    }

    public long countFeedback() {
        Long n = jdbc.queryForObject("select count(*) from t_feedback", Long.class);
        return n == null ? 0 : n;
    }

    /** 某个行程下大家留下的评价，带昵称，新的在前 */
    public List<Map<String, Object>> listFeedbackByPlan(Long planId) {
        return jdbc.queryForList(
                "select f.id, f.plan_id, f.user_id, f.rating, f.content, f.created_at, "
                        + "coalesce(u.nickname, u.username, '游客') as nickname "
                        + "from t_feedback f left join t_user u on u.id = f.user_id "
                        + "where f.plan_id = ? order by f.id desc", planId);
    }

    /** 后台看所有评价（模块 9 的内容运营） */    public List<Map<String, Object>> listFeedbackAll(int limit) {
        return jdbc.queryForList(
                "select f.id, f.plan_id, f.user_id, f.rating, f.content, f.created_at, "
                        + "coalesce(u.nickname, u.username, '游客') as nickname, "
                        + "p.title as plan_title "
                        + "from t_feedback f left join t_user u on u.id = f.user_id "
                        + "left join t_plan p on p.id = f.plan_id "
                        + "order by f.id desc limit ?", limit);
    }

    public Double avgRating() {
        return jdbc.queryForObject("select coalesce(avg(rating),0) from t_feedback", Double.class);
    }

    /** 清单使用情况：打包清单的总条数 / 已勾选条数（模块 9 要的「清单使用情况」） */
    public long countPackingTotal() {
        Long n = jdbc.queryForObject("select count(*) from t_packing_item", Long.class);
        return n == null ? 0 : n;
    }

    public long countPackingChecked() {
        Long n = jdbc.queryForObject("select count(*) from t_packing_item where checked = 1", Long.class);
        return n == null ? 0 : n;
    }

    /** 用过的打包模板数量（同一个人存两次算两个，够看趋势） */
    public long countPackingTemplates() {
        Long n = jdbc.queryForObject("select count(*) from t_packing_template", Long.class);
        return n == null ? 0 : n;
    }

    /** 被「采纳」过的方案数：生成之后至少分享出去过一次，或者存过版本 —— 说明用户真拿去用了 */
    public long countAdoptedPlans() {
        Long shared = jdbc.queryForObject(
                "select count(distinct plan_id) from t_share where plan_id is not null", Long.class);
        Long versioned = jdbc.queryForObject(
                "select count(distinct plan_id) from t_plan_version where plan_id is not null", Long.class);
        long a = shared == null ? 0 : shared;
        long b = versioned == null ? 0 : versioned;
        // 两个集合可能有重叠，取较大值当近似值，别让界面上的采纳率超过 100%
        return Math.max(a, b);
    }

    // ---------------- 事件 ----------------

    public void insertEvent(String type, Long targetId, Long userId) {
        jdbc.update("insert into t_stat_event(event_type,target_id,user_id) values(?,?,?)", type, targetId, userId);
    }

    public long countEvent(String type) {
        Long n = jdbc.queryForObject("select count(*) from t_stat_event where event_type = ?", Long.class, type);
        return n == null ? 0 : n;
    }

    public List<StatEvent> recentEvents(int limit) {
        return jdbc.query("select * from t_stat_event order by id desc limit ?", EVENT_MAPPER, limit);
    }

    // ---------------- 报表聚合 ----------------

    /** 热门目的地：按方案数量排序 */
    public List<Map<String, Object>> hotCities(int limit) {
        return jdbc.queryForList("select c.name as name, count(p.id) as cnt from t_city c "
                + "left join t_plan p on p.city_id = c.id group by c.name order by cnt desc limit ?", limit);
    }

    /** 用户偏好分布：把 preference_tags 按逗号拆开后统计 */
    public List<Map<String, Object>> preferenceDistribution() {
        return jdbc.queryForList("select preference_tags as tags, count(*) as cnt from t_user "
                + "where preference_tags is not null and preference_tags <> '' group by preference_tags");
    }

    /** 每天新增方案数（最近 7 天）。day 是 SQL 保留字，别名用 stat_day 避免 H2/MySQL 报语法错 */
    public List<Map<String, Object>> dailyPlans() {
        return jdbc.queryForList("select cast(created_at as date) as stat_day, count(*) as cnt from t_plan "
                + "group by cast(created_at as date) order by stat_day desc limit 7");
    }

    /** 方案「生成 → 采纳」转化：生成事件数 vs 保存的方案数 */
    public long countEventByType(String type) {
        return countEvent(type);
    }

    /**
     * 删除行程时清掉指向它的收藏和评价。
     * 不清的话，用户的"我的收藏"里会出现一个点进去就报"行程不存在"的条目。
     */
    public void deleteAllOfPlan(Long planId) {
        jdbc.update("delete from t_favorite where target_type = 'PLAN' and target_id = ?", planId);
        jdbc.update("delete from t_feedback where plan_id = ?", planId);
    }
}
