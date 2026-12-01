package com.travel.dao;

import com.travel.model.Plan;
import com.travel.model.PlanDay;
import org.springframework.jdbc.core.BeanPropertyRowMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.List;

/**
 * 行程方案 t_plan、行程每日 t_plan_day。
 */
@Repository
public class PlanDao {

    private static final RowMapper<Plan> PLAN_MAPPER = BeanPropertyRowMapper.newInstance(Plan.class);
    private static final RowMapper<PlanDay> DAY_MAPPER = BeanPropertyRowMapper.newInstance(PlanDay.class);

    private final JdbcTemplate jdbc;

    public PlanDao(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public Long insert(Plan p) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(
                    "insert into t_plan(user_id,title,city_id,from_city,start_date,days,people,budget_total,budget_ticket,"
                            + "budget_food,budget_hotel,budget_transport,pace,tags,status,is_template,source,reason,"
                            + "generate_millis,created_at,updated_at) "
                            + "values(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP)",
                    new String[]{"id"});
            ps.setLong(1, p.getUserId());
            ps.setString(2, p.getTitle());
            ps.setLong(3, p.getCityId());
            ps.setString(4, p.getFromCity());
            ps.setDate(5, p.getStartDate() == null ? null : Date.valueOf(p.getStartDate()));
            ps.setInt(6, p.getDays() == null ? 1 : p.getDays());
            ps.setInt(7, p.getPeople() == null ? 1 : p.getPeople());
            ps.setBigDecimal(8, p.getBudgetTotal());
            ps.setBigDecimal(9, p.getBudgetTicket());
            ps.setBigDecimal(10, p.getBudgetFood());
            ps.setBigDecimal(11, p.getBudgetHotel());
            ps.setBigDecimal(12, p.getBudgetTransport());
            ps.setString(13, p.getPace());
            ps.setString(14, p.getTags());
            ps.setString(15, p.getStatus() == null ? "DRAFT" : p.getStatus());
            ps.setInt(16, p.getIsTemplate() == null ? 0 : p.getIsTemplate());
            ps.setString(17, p.getSource() == null ? "MANUAL" : p.getSource());
            ps.setString(18, p.getReason());
            ps.setLong(19, p.getGenerateMillis() == null ? 0L : p.getGenerateMillis());
            return ps;
        }, keyHolder);
        Number key = keyHolder.getKey();
        return key == null ? null : key.longValue();
    }

    /** 查方案时顺带把城市名带出来 */
    public Plan findById(Long id) {
        List<Plan> list = jdbc.query(
                "select p.*, c.name as city_name from t_plan p left join t_city c on p.city_id = c.id where p.id = ?",
                PLAN_MAPPER, id);
        return list.isEmpty() ? null : list.get(0);
    }

    public List<Plan> listByUser(Long userId) {
        return jdbc.query("select p.*, c.name as city_name from t_plan p left join t_city c on p.city_id = c.id "
                + "where p.user_id = ? order by p.updated_at desc", PLAN_MAPPER, userId);
    }

    public void updateBasic(Plan p) {
        jdbc.update("update t_plan set title=?,start_date=?,days=?,people=?,budget_total=?,budget_ticket=?,"
                        + "budget_food=?,budget_hotel=?,budget_transport=?,pace=?,tags=?,status=?,updated_at=CURRENT_TIMESTAMP where id=?",
                p.getTitle(), p.getStartDate() == null ? null : Date.valueOf(p.getStartDate()), p.getDays(), p.getPeople(),
                p.getBudgetTotal(), p.getBudgetTicket(), p.getBudgetFood(), p.getBudgetHotel(), p.getBudgetTransport(),
                p.getPace(), p.getTags(), p.getStatus(), p.getId());
    }

    public void updateStatus(Long id, String status) {
        jdbc.update("update t_plan set status=?, updated_at=CURRENT_TIMESTAMP where id=?", status, id);
    }

    public void touch(Long id) {
        jdbc.update("update t_plan set updated_at=CURRENT_TIMESTAMP where id=?", id);
    }

    public void delete(Long id) {
        jdbc.update("delete from t_plan where id = ?", id);
    }

    public long countAll() {
        Long n = jdbc.queryForObject("select count(*) from t_plan", Long.class);
        return n == null ? 0 : n;
    }

    public long countByUser(Long userId) {
        Long n = jdbc.queryForObject("select count(*) from t_plan where user_id = ?", Long.class, userId);
        return n == null ? 0 : n;
    }

    // ---------------- 每日 ----------------

    public void deleteDays(Long planId) {
        jdbc.update("delete from t_plan_day where plan_id = ?", planId);
    }

    public void insertDay(PlanDay d) {
        jdbc.update("insert into t_plan_day(plan_id,day_index,plan_date,note) values(?,?,?,?)",
                d.getPlanId(), d.getDayIndex(), d.getPlanDate() == null ? null : Date.valueOf(d.getPlanDate()), d.getNote());
    }

    public List<PlanDay> listDays(Long planId) {
        return jdbc.query("select * from t_plan_day where plan_id = ? order by day_index", DAY_MAPPER, planId);
    }
}
