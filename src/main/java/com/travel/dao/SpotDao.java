package com.travel.dao;

import com.travel.model.FoodShop;
import com.travel.model.Spot;
import org.springframework.jdbc.core.BeanPropertyRowMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

/**
 * 景点表 t_spot、美食店铺表 t_food_shop。
 */
@Repository
public class SpotDao {

    private static final RowMapper<Spot> SPOT_MAPPER = BeanPropertyRowMapper.newInstance(Spot.class);
    private static final RowMapper<FoodShop> FOOD_MAPPER = BeanPropertyRowMapper.newInstance(FoodShop.class);

    private final JdbcTemplate jdbc;

    public SpotDao(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    // ---------------- 景点 ----------------

    /** 某个城市的上架景点（带关键词和标签筛选） */
    public List<Spot> listOnline(Long cityId, String keyword, String tag) {
        StringBuilder sql = new StringBuilder("select * from t_spot where status = 1");
        List<Object> args = new ArrayList<>();
        if (cityId != null) {
            sql.append(" and city_id = ?");
            args.add(cityId);
        }
        if (keyword != null && !keyword.isBlank()) {
            sql.append(" and (name like ? or intro like ?)");
            args.add("%" + keyword + "%");
            args.add("%" + keyword + "%");
        }
        if (tag != null && !tag.isBlank()) {
            sql.append(" and tags like ?");
            args.add("%" + tag + "%");
        }
        sql.append(" order by sort_no, id");
        return jdbc.query(sql.toString(), SPOT_MAPPER, args.toArray());
    }

    /** 生成行程时用：取某城市全部上架景点 */
    public List<Spot> listByCity(Long cityId) {
        return jdbc.query("select * from t_spot where city_id = ? and status = 1 order by sort_no, id", SPOT_MAPPER, cityId);
    }

    public Spot findById(Long id) {
        List<Spot> list = jdbc.query("select * from t_spot where id = ?", SPOT_MAPPER, id);
        return list.isEmpty() ? null : list.get(0);
    }

    /** 后台分页（含下架） */
    public List<Spot> page(Long cityId, String keyword, int offset, int size) {
        StringBuilder sql = new StringBuilder("select * from t_spot where 1=1");
        List<Object> args = new ArrayList<>();
        if (cityId != null) {
            sql.append(" and city_id = ?");
            args.add(cityId);
        }
        if (keyword != null && !keyword.isBlank()) {
            sql.append(" and name like ?");
            args.add("%" + keyword + "%");
        }
        sql.append(" order by id desc limit ? offset ?");
        args.add(size);
        args.add(offset);
        return jdbc.query(sql.toString(), SPOT_MAPPER, args.toArray());
    }

    public long count(Long cityId, String keyword) {
        StringBuilder sql = new StringBuilder("select count(*) from t_spot where 1=1");
        List<Object> args = new ArrayList<>();
        if (cityId != null) {
            sql.append(" and city_id = ?");
            args.add(cityId);
        }
        if (keyword != null && !keyword.isBlank()) {
            sql.append(" and name like ?");
            args.add("%" + keyword + "%");
        }
        Long n = jdbc.queryForObject(sql.toString(), Long.class, args.toArray());
        return n == null ? 0 : n;
    }

    public long countAll() {
        Long n = jdbc.queryForObject("select count(*) from t_spot", Long.class);
        return n == null ? 0 : n;
    }

    public Long insert(Spot s) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(
                    "insert into t_spot(city_id,name,intro,open_time,ticket_price,suggest_minutes,per_capita,"
                            + "tags,season,crowd,lat,lng,img,sort_no,status) values(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
                    new String[]{"id"});
            ps.setLong(1, s.getCityId());
            ps.setString(2, s.getName());
            ps.setString(3, s.getIntro());
            ps.setString(4, s.getOpenTime());
            ps.setBigDecimal(5, s.getTicketPrice());
            ps.setInt(6, s.getSuggestMinutes() == null ? 90 : s.getSuggestMinutes());
            ps.setBigDecimal(7, s.getPerCapita());
            ps.setString(8, s.getTags());
            ps.setString(9, s.getSeason());
            ps.setString(10, s.getCrowd());
            ps.setObject(11, s.getLat());
            ps.setObject(12, s.getLng());
            ps.setString(13, s.getImg());
            ps.setInt(14, s.getSortNo() == null ? 0 : s.getSortNo());
            ps.setInt(15, s.getStatus() == null ? 1 : s.getStatus());
            return ps;
        }, keyHolder);
        Number key = keyHolder.getKey();
        return key == null ? null : key.longValue();
    }

    public void update(Spot s) {
        jdbc.update("update t_spot set city_id=?,name=?,intro=?,open_time=?,ticket_price=?,suggest_minutes=?,per_capita=?,"
                        + "tags=?,season=?,crowd=?,lat=?,lng=?,img=?,sort_no=?,status=? where id=?",
                s.getCityId(), s.getName(), s.getIntro(), s.getOpenTime(), s.getTicketPrice(), s.getSuggestMinutes(),
                s.getPerCapita(), s.getTags(), s.getSeason(), s.getCrowd(), s.getLat(), s.getLng(), s.getImg(),
                s.getSortNo(), s.getStatus(), s.getId());
    }

    public void updateStatus(Long id, int status) {
        jdbc.update("update t_spot set status=? where id=?", status, id);
    }

    public void delete(Long id) {
        jdbc.update("delete from t_spot where id = ?", id);
    }

    // ---------------- 美食店铺 ----------------

    public List<FoodShop> listFoods(Long cityId) {
        return jdbc.query("select * from t_food_shop where city_id = ? and status = 1 order by id", FOOD_MAPPER, cityId);
    }

    public FoodShop findFoodById(Long id) {
        List<FoodShop> list = jdbc.query("select * from t_food_shop where id = ?", FOOD_MAPPER, id);
        return list.isEmpty() ? null : list.get(0);
    }

    public long countFood() {
        Long n = jdbc.queryForObject("select count(*) from t_food_shop", Long.class);
        return n == null ? 0 : n;
    }

    public Long insertFood(FoodShop f) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(
                    "insert into t_food_shop(city_id,name,dish,per_capita,address,open_time,tags,lat,lng,status) "
                            + "values(?,?,?,?,?,?,?,?,?,1)", new String[]{"id"});
            ps.setLong(1, f.getCityId());
            ps.setString(2, f.getName());
            ps.setString(3, f.getDish());
            ps.setBigDecimal(4, f.getPerCapita());
            ps.setString(5, f.getAddress());
            ps.setString(6, f.getOpenTime());
            ps.setString(7, f.getTags());
            ps.setObject(8, f.getLat());
            ps.setObject(9, f.getLng());
            return ps;
        }, keyHolder);
        Number key = keyHolder.getKey();
        return key == null ? null : key.longValue();
    }
}
