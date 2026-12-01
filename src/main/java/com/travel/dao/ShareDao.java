package com.travel.dao;

import com.travel.model.Comment;
import com.travel.model.PlanMember;
import com.travel.model.PlanVersion;
import com.travel.model.Share;
import org.springframework.jdbc.core.BeanPropertyRowMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.PreparedStatement;
import java.sql.Timestamp;
import java.util.List;

/**
 * 协作相关：分享链接、协作成员、留言、历史版本。
 */
@Repository
public class ShareDao {

    private static final RowMapper<Share> SHARE_MAPPER = BeanPropertyRowMapper.newInstance(Share.class);
    private static final RowMapper<PlanMember> MEMBER_MAPPER = BeanPropertyRowMapper.newInstance(PlanMember.class);
    private static final RowMapper<Comment> COMMENT_MAPPER = BeanPropertyRowMapper.newInstance(Comment.class);
    private static final RowMapper<PlanVersion> VERSION_MAPPER = BeanPropertyRowMapper.newInstance(PlanVersion.class);

    private final JdbcTemplate jdbc;

    public ShareDao(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    // ---------------- 分享 ----------------

    public void insertShare(Share s) {
        KeyHolder kh = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(
                    "insert into t_share(plan_id,token,permission,created_by,expire_at,status) values(?,?,?,?,?,1)",
                    new String[]{"id"});
            ps.setLong(1, s.getPlanId());
            ps.setString(2, s.getToken());
            ps.setString(3, s.getPermission());
            ps.setLong(4, s.getCreatedBy());
            if (s.getExpireAt() == null) {
                ps.setTimestamp(5, null);
            } else {
                ps.setTimestamp(5, Timestamp.valueOf(s.getExpireAt()));
            }
            return ps;
        }, kh);
        if (kh.getKey() != null) {
            s.setId(kh.getKey().longValue());
        }
    }

    public Share findById(Long id) {
        List<Share> list = jdbc.query("select * from t_share where id = ?", SHARE_MAPPER, id);
        return list.isEmpty() ? null : list.get(0);
    }

    public Share findByToken(String token) {
        List<Share> list = jdbc.query("select * from t_share where token = ? and status = 1", SHARE_MAPPER, token);
        return list.isEmpty() ? null : list.get(0);
    }

    public List<Share> listByPlan(Long planId) {
        return jdbc.query("select * from t_share where plan_id = ? and status = 1 order by id desc", SHARE_MAPPER, planId);
    }

    public void disableShare(Long id) {
        jdbc.update("update t_share set status = 0 where id = ?", id);
    }

    // ---------------- 协作成员 ----------------

    public void insertMember(PlanMember m) {
        jdbc.update("insert into t_plan_member(plan_id,user_id,role) values(?,?,?)",
                m.getPlanId(), m.getUserId(), m.getRole() == null ? "EDITOR" : m.getRole());
    }

    public List<PlanMember> listMembers(Long planId) {
        return jdbc.query("select * from t_plan_member where plan_id = ?", MEMBER_MAPPER, planId);
    }

    /** 判断某人是不是这个行程的成员，是就返回成员记录 */
    public PlanMember findMember(Long planId, Long userId) {
        List<PlanMember> list = jdbc.query("select * from t_plan_member where plan_id = ? and user_id = ?",
                MEMBER_MAPPER, planId, userId);
        return list.isEmpty() ? null : list.get(0);
    }

    public void deleteMember(Long planId, Long userId) {
        jdbc.update("delete from t_plan_member where plan_id = ? and user_id = ?", planId, userId);
    }

    // ---------------- 留言 ----------------

    public void insertComment(Comment c) {
        KeyHolder kh = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(
                    "insert into t_comment(plan_id,user_id,content) values(?,?,?)",
                    new String[]{"id"});
            ps.setLong(1, c.getPlanId());
            ps.setLong(2, c.getUserId());
            ps.setString(3, c.getContent());
            return ps;
        }, kh);
        if (kh.getKey() != null) {
            c.setId(kh.getKey().longValue());
        }
    }

    public List<Comment> listComments(Long planId) {
        return jdbc.query("select c.*, u.nickname from t_comment c left join t_user u on c.user_id = u.id "
                + "where c.plan_id = ? order by c.id asc", COMMENT_MAPPER, planId);
    }

    public Comment findComment(Long id) {
        List<Comment> list = jdbc.query("select * from t_comment where id = ?", COMMENT_MAPPER, id);
        return list.isEmpty() ? null : list.get(0);
    }

    public void deleteComment(Long id) {
        jdbc.update("delete from t_comment where id = ?", id);
    }

    // ---------------- 历史版本 ----------------

    public int nextVersionNo(Long planId) {
        Integer max = jdbc.queryForObject("select coalesce(max(version_no),0) from t_plan_version where plan_id = ?",
                Integer.class, planId);
        return (max == null ? 0 : max) + 1;
    }

    public void insertVersion(PlanVersion v) {
        jdbc.update("insert into t_plan_version(plan_id,version_no,snapshot_json,created_by) values(?,?,?,?)",
                v.getPlanId(), v.getVersionNo(), v.getSnapshotJson(), v.getCreatedBy());
    }

    public List<PlanVersion> listVersions(Long planId) {
        return jdbc.query("select id,plan_id,version_no,created_by,created_at from t_plan_version "
                + "where plan_id = ? order by version_no desc", VERSION_MAPPER, planId);
    }

    public PlanVersion findVersion(Long id) {
        List<PlanVersion> list = jdbc.query("select * from t_plan_version where id = ?", VERSION_MAPPER, id);
        return list.isEmpty() ? null : list.get(0);
    }

    /**
     * 删除行程时，把挂在它身上的协作数据一起清掉。
     * 不清理的话，分享链接会指向一个已经不存在的行程（虽然读取时会报"行程不存在"，
     * 但链接记录、留言、版本会一直留在库里，统计数字也跟着虚高）。
     */
    public void deleteAllOfPlan(Long planId) {
        jdbc.update("delete from t_share where plan_id = ?", planId);
        jdbc.update("delete from t_plan_member where plan_id = ?", planId);
        jdbc.update("delete from t_comment where plan_id = ?", planId);
        jdbc.update("delete from t_plan_version where plan_id = ?", planId);
    }
}
