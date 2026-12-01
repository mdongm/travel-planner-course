package com.travel.dao;

import com.travel.model.PackingItem;
import com.travel.model.PackingTemplate;
import org.springframework.jdbc.core.BeanPropertyRowMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 打包清单 t_packing_item、打包模板 t_packing_template。
 */
@Repository
public class PackingDao {

    private static final RowMapper<PackingItem> ITEM_MAPPER = BeanPropertyRowMapper.newInstance(PackingItem.class);
    private static final RowMapper<PackingTemplate> TPL_MAPPER = BeanPropertyRowMapper.newInstance(PackingTemplate.class);

    private final JdbcTemplate jdbc;

    public PackingDao(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void insertItem(PackingItem item) {
        jdbc.update("insert into t_packing_item(plan_id,user_id,category,name,checked,sort_no) values(?,?,?,?,?,?)",
                item.getPlanId(), item.getUserId(), item.getCategory(), item.getName(),
                item.getChecked() == null ? 0 : item.getChecked(),
                item.getSortNo() == null ? 0 : item.getSortNo());
    }

    public List<PackingItem> listItems(Long planId) {
        return jdbc.query("select * from t_packing_item where plan_id = ? order by category, sort_no, id",
                ITEM_MAPPER, planId);
    }

    public PackingItem findItem(Long id) {
        List<PackingItem> list = jdbc.query("select * from t_packing_item where id = ?", ITEM_MAPPER, id);
        return list.isEmpty() ? null : list.get(0);
    }

    public void updateChecked(Long id, int checked) {
        jdbc.update("update t_packing_item set checked = ? where id = ?", checked, id);
    }

    public void deleteItem(Long id) {
        jdbc.update("delete from t_packing_item where id = ?", id);
    }

    public void deleteByPlan(Long planId) {
        jdbc.update("delete from t_packing_item where plan_id = ?", planId);
    }

    public long countByPlan(Long planId) {
        Long n = jdbc.queryForObject("select count(*) from t_packing_item where plan_id = ?", Long.class, planId);
        return n == null ? 0 : n;
    }

    // ---------------- 模板 ----------------

    public void insertTemplate(PackingTemplate t) {
        jdbc.update("insert into t_packing_template(user_id,name,items_json) values(?,?,?)",
                t.getUserId(), t.getName(), t.getItemsJson());
    }

    public List<PackingTemplate> listTemplates(Long userId) {
        return jdbc.query("select * from t_packing_template where user_id = ? order by id desc", TPL_MAPPER, userId);
    }

    public PackingTemplate findTemplate(Long id) {
        List<PackingTemplate> list = jdbc.query("select * from t_packing_template where id = ?", TPL_MAPPER, id);
        return list.isEmpty() ? null : list.get(0);
    }

    public void deleteTemplate(Long id) {
        jdbc.update("delete from t_packing_template where id = ?", id);
    }
}
