package com.travel.dao;

import com.travel.model.PlanItem;
import org.springframework.jdbc.core.BeanPropertyRowMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 行程节点 t_plan_item（每天具体去哪些景点、几点到几点）。
 */
@Repository
public class PlanItemDao {

    private static final RowMapper<PlanItem> MAPPER = BeanPropertyRowMapper.newInstance(PlanItem.class);

    private final JdbcTemplate jdbc;

    public PlanItemDao(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** 查询整个行程的所有节点，顺带带出景点名称和坐标 */
    public List<PlanItem> listByPlan(Long planId) {
        // 景点用 join 出来的名字；餐饮节点没有 spot_id，用自己存的 spot_name
        return jdbc.query("select i.id, i.plan_id, i.day_index, i.seq, i.spot_id, "
                + "coalesce(s.name, i.spot_name) as spot_name, "
                + "i.start_time, i.end_time, i.duration_minutes, i.transport_mode, i.transport_minutes, "
                + "i.locked, i.remark, s.lat, s.lng, s.tags "
                + "from t_plan_item i left join t_spot s on i.spot_id = s.id "
                + "where i.plan_id = ? order by i.day_index, i.seq, i.id", MAPPER, planId);
    }

    public PlanItem findById(Long id) {
        List<PlanItem> list = jdbc.query("select * from t_plan_item where id = ?", MAPPER, id);
        return list.isEmpty() ? null : list.get(0);
    }

    public void insert(PlanItem item) {
        jdbc.update("insert into t_plan_item(plan_id,day_index,seq,spot_id,spot_name,start_time,end_time,"
                        + "duration_minutes,transport_mode,transport_minutes,locked,remark) values(?,?,?,?,?,?,?,?,?,?,?,?)",
                item.getPlanId(), item.getDayIndex(), item.getSeq(), item.getSpotId(), item.getSpotName(),
                item.getStartTime(), item.getEndTime(), item.getDurationMinutes(), item.getTransportMode(),
                item.getTransportMinutes(), item.getLocked() == null ? 0 : item.getLocked(), item.getRemark());
    }

    public void update(PlanItem item) {
        jdbc.update("update t_plan_item set day_index=?,seq=?,spot_id=?,spot_name=?,start_time=?,end_time=?,"
                        + "duration_minutes=?,transport_mode=?,transport_minutes=?,locked=?,remark=? where id=?",
                item.getDayIndex(), item.getSeq(), item.getSpotId(), item.getSpotName(), item.getStartTime(),
                item.getEndTime(), item.getDurationMinutes(), item.getTransportMode(),
                item.getTransportMinutes(), item.getLocked() == null ? 0 : item.getLocked(),
                item.getRemark(), item.getId());
    }

    public void delete(Long id) {
        jdbc.update("delete from t_plan_item where id = ?", id);
    }

    public void deleteByPlan(Long planId) {
        jdbc.update("delete from t_plan_item where plan_id = ?", planId);
    }

    /** 重新排序：只改顺序号和所属天 */
    public void updatePosition(Long id, int dayIndex, int seq) {
        jdbc.update("update t_plan_item set day_index=?, seq=? where id=?", dayIndex, seq, id);
    }

    /** 当天已有节点数量，用来决定新节点排第几 */
    public int countByDay(Long planId, int dayIndex) {
        Integer n = jdbc.queryForObject("select count(*) from t_plan_item where plan_id=? and day_index=?",
                Integer.class, planId, dayIndex);
        return n == null ? 0 : n;
    }
}
