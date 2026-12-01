package com.travel.dao;

import com.travel.model.City;
import com.travel.model.HotelZone;
import com.travel.model.Transport;
import org.springframework.jdbc.core.BeanPropertyRowMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.List;

/**
 * 目的地相关：城市、住宿区域、交通方式。
 */
@Repository
public class CityDao {

    private static final RowMapper<City> CITY_MAPPER = BeanPropertyRowMapper.newInstance(City.class);
    private static final RowMapper<HotelZone> HOTEL_MAPPER = BeanPropertyRowMapper.newInstance(HotelZone.class);
    private static final RowMapper<Transport> TRANSPORT_MAPPER = BeanPropertyRowMapper.newInstance(Transport.class);

    private final JdbcTemplate jdbc;

    public CityDao(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    // ---------------- 城市 ----------------

    /** 前台只看上架的城市 */
    public List<City> listOnline() {
        return jdbc.query("select * from t_city where status = 1 order by sort_no, id", CITY_MAPPER);
    }

    /** 后台看全部（含下架） */
    public List<City> listAll() {
        return jdbc.query("select * from t_city order by sort_no, id", CITY_MAPPER);
    }

    public City findById(Long id) {
        List<City> list = jdbc.query("select * from t_city where id = ?", CITY_MAPPER, id);
        return list.isEmpty() ? null : list.get(0);
    }

    public long countAll() {
        Long n = jdbc.queryForObject("select count(*) from t_city", Long.class);
        return n == null ? 0 : n;
    }

    public Long insert(City c) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(
                    "insert into t_city(name,province,intro,cover_img,tags,season,lat,lng,sort_no,status) "
                            + "values(?,?,?,?,?,?,?,?,?,?)", new String[]{"id"});
            ps.setString(1, c.getName());
            ps.setString(2, c.getProvince());
            ps.setString(3, c.getIntro());
            ps.setString(4, c.getCoverImg());
            ps.setString(5, c.getTags());
            ps.setString(6, c.getSeason());
            ps.setObject(7, c.getLat());
            ps.setObject(8, c.getLng());
            ps.setInt(9, c.getSortNo() == null ? 0 : c.getSortNo());
            ps.setInt(10, c.getStatus() == null ? 1 : c.getStatus());
            return ps;
        }, keyHolder);
        Number key = keyHolder.getKey();
        return key == null ? null : key.longValue();
    }

    public void update(City c) {
        jdbc.update("update t_city set name=?,province=?,intro=?,cover_img=?,tags=?,season=?,lat=?,lng=?,sort_no=?,status=? where id=?",
                c.getName(), c.getProvince(), c.getIntro(), c.getCoverImg(), c.getTags(), c.getSeason(),
                c.getLat(), c.getLng(), c.getSortNo(), c.getStatus(), c.getId());
    }

    public void updateStatus(Long id, int status) {
        jdbc.update("update t_city set status=? where id=?", status, id);
    }

    // ---------------- 住宿区域 ----------------

    public List<HotelZone> listHotels(Long cityId) {
        return jdbc.query("select * from t_hotel_zone where city_id = ? and status = 1 order by avg_price", HOTEL_MAPPER, cityId);
    }

    // ---------------- 交通方式 ----------------

    public List<Transport> listTransports(Long cityId) {
        return jdbc.query("select * from t_transport where city_id = ? and status = 1 order by id", TRANSPORT_MAPPER, cityId);
    }
}
