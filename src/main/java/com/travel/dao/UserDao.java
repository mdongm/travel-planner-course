package com.travel.dao;

import com.travel.model.User;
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
 * 用户表操作（t_user）。
 * 所有 SQL 都写在这里，Service 只调方法，不直接碰数据库。
 */
@Repository
public class UserDao {

    private static final RowMapper<User> MAPPER = BeanPropertyRowMapper.newInstance(User.class);

    private final JdbcTemplate jdbc;

    public UserDao(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public User findByUsername(String username) {
        List<User> list = jdbc.query("select * from t_user where username = ?", MAPPER, username);
        return list.isEmpty() ? null : list.get(0);
    }

    public User findById(Long id) {
        List<User> list = jdbc.query("select * from t_user where id = ?", MAPPER, id);
        return list.isEmpty() ? null : list.get(0);
    }

    public long countAll() {
        Long n = jdbc.queryForObject("select count(*) from t_user", Long.class);
        return n == null ? 0 : n;
    }

    /** 新增用户，返回自增主键 */
    public Long insert(User u) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(
                    "insert into t_user(username,password,nickname,email,phone,role,status,"
                            + "preference_tags,pace,crowd,diet_taboo,created_at,updated_at) "
                            + "values(?,?,?,?,?,?,?,?,?,?,?,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP)",
                    new String[]{"id"});
            ps.setString(1, u.getUsername());
            ps.setString(2, u.getPassword());
            ps.setString(3, u.getNickname());
            ps.setString(4, u.getEmail());
            ps.setString(5, u.getPhone());
            ps.setString(6, u.getRole());
            ps.setInt(7, u.getStatus() == null ? 1 : u.getStatus());
            ps.setString(8, u.getPreferenceTags());
            ps.setString(9, u.getPace());
            ps.setString(10, u.getCrowd());
            ps.setString(11, u.getDietTaboo());
            return ps;
        }, keyHolder);
        Number key = keyHolder.getKey();
        return key == null ? null : key.longValue();
    }

    /** 更新个人资料（不包含密码） */
    public void updateProfile(User u) {
        jdbc.update("update t_user set nickname=?, email=?, phone=?, preference_tags=?, pace=?, crowd=?, diet_taboo=?, updated_at=CURRENT_TIMESTAMP where id=?",
                u.getNickname(), u.getEmail(), u.getPhone(), u.getPreferenceTags(),
                u.getPace(), u.getCrowd(), u.getDietTaboo(), u.getId());
    }

    public void updatePassword(Long id, String encodedPassword) {
        jdbc.update("update t_user set password=?, updated_at=CURRENT_TIMESTAMP where id=?", encodedPassword, id);
    }

    public void updateStatus(Long id, int status) {
        jdbc.update("update t_user set status=?, updated_at=CURRENT_TIMESTAMP where id=?", status, id);
    }

    public void updateRole(Long id, String role) {
        jdbc.update("update t_user set role=?, updated_at=CURRENT_TIMESTAMP where id=?", role, id);
    }

    /** 后台分页查询，keyword 可搜用户名或昵称 */
    public List<User> page(String keyword, int offset, int size) {
        String like = "%" + (keyword == null ? "" : keyword) + "%";
        return jdbc.query("select * from t_user where username like ? or nickname like ? order by id desc limit ? offset ?",
                MAPPER, like, like, size, offset);
    }

    public long count(String keyword) {
        String like = "%" + (keyword == null ? "" : keyword) + "%";
        Long n = jdbc.queryForObject("select count(*) from t_user where username like ? or nickname like ?",
                Long.class, like, like);
        return n == null ? 0 : n;
    }
}
