package com.travel.dao;

import com.travel.model.ApiConfig;
import com.travel.model.AuditRecord;
import com.travel.model.OperationLog;
import org.springframework.jdbc.core.BeanPropertyRowMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 操作日志、接口配置、内容审核（主要给管理后台用）。
 */
@Repository
public class AdminDao {

    private static final RowMapper<OperationLog> LOG_MAPPER = BeanPropertyRowMapper.newInstance(OperationLog.class);
    private static final RowMapper<ApiConfig> CONFIG_MAPPER = BeanPropertyRowMapper.newInstance(ApiConfig.class);
    private static final RowMapper<AuditRecord> AUDIT_MAPPER = BeanPropertyRowMapper.newInstance(AuditRecord.class);

    private final JdbcTemplate jdbc;

    public AdminDao(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    // ---------------- 操作日志 ----------------

    public void insertLog(Long userId, String username, String action, String detail, String ip) {
        jdbc.update("insert into t_operation_log(user_id,username,action,detail,ip) values(?,?,?,?,?)",
                userId, username, action, detail, ip);
    }

    public List<OperationLog> pageLogs(String action, int offset, int size) {
        if (action == null || action.isBlank()) {
            return jdbc.query("select * from t_operation_log order by id desc limit ? offset ?", LOG_MAPPER, size, offset);
        }
        return jdbc.query("select * from t_operation_log where action like ? order by id desc limit ? offset ?",
                LOG_MAPPER, "%" + action + "%", size, offset);
    }

    public long countLogs(String action) {
        if (action == null || action.isBlank()) {
            Long n = jdbc.queryForObject("select count(*) from t_operation_log", Long.class);
            return n == null ? 0 : n;
        }
        Long n = jdbc.queryForObject("select count(*) from t_operation_log where action like ?", Long.class, "%" + action + "%");
        return n == null ? 0 : n;
    }

    // ---------------- 接口配置 ----------------

    public List<ApiConfig> listConfigs() {
        return jdbc.query("select * from t_api_config order by id", CONFIG_MAPPER);
    }

    public ApiConfig findConfig(String key) {
        List<ApiConfig> list = jdbc.query("select * from t_api_config where config_key = ?", CONFIG_MAPPER, key);
        return list.isEmpty() ? null : list.get(0);
    }

    public void saveConfig(String key, String value, String remark) {
        ApiConfig exist = findConfig(key);
        if (exist == null) {
            jdbc.update("insert into t_api_config(config_key,config_value,remark,updated_at) "
                    + "values(?,?,?,CURRENT_TIMESTAMP)", key, value, remark);
        } else {
            jdbc.update("update t_api_config set config_value=?, remark=?, updated_at=CURRENT_TIMESTAMP where config_key=?",
                    value, remark, key);
        }
    }

    // ---------------- 内容审核 ----------------

    public void insertAudit(String targetType, Long targetId, String content, String reason) {
        jdbc.update("insert into t_audit_record(target_type,target_id,content,reason,status) values(?,?,?,?,'PENDING')",
                targetType, targetId, content, reason);
    }

    public List<AuditRecord> listAudits(String status) {
        if (status == null || status.isBlank()) {
            return jdbc.query("select * from t_audit_record order by id desc limit 100", AUDIT_MAPPER);
        }
        return jdbc.query("select * from t_audit_record where status = ? order by id desc limit 100", AUDIT_MAPPER, status);
    }

    public AuditRecord findAudit(Long id) {
        List<AuditRecord> list = jdbc.query("select * from t_audit_record where id = ?", AUDIT_MAPPER, id);
        return list.isEmpty() ? null : list.get(0);
    }

    public void updateAuditStatus(Long id, String status) {
        jdbc.update("update t_audit_record set status = ? where id = ?", status, id);
    }
}
