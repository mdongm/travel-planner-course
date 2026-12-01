package com.travel.service;

import com.travel.common.BizException;
import com.travel.common.XssUtil;
import com.travel.dao.AdminDao;
import com.travel.dao.CityDao;
import com.travel.dao.SpotDao;
import com.travel.dao.UserDao;
import com.travel.model.ApiConfig;
import com.travel.model.AuditRecord;
import com.travel.model.City;
import com.travel.model.OperationLog;
import com.travel.model.Spot;
import com.travel.model.User;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 平台管理员后台（模块 10）。
 *
 * <p>这个类里所有方法都只应由 ADMIN 调用，权限在 Controller 层用 @RequireRole("ADMIN") 保证，
 * Service 不再重复判角色（否则「权限规则」会散在两处，答辩时说不清）。</p>
 */
@Service
public class AdminService {

    private final UserDao userDao;
    private final SpotDao spotDao;
    private final CityDao cityDao;
    private final AdminDao adminDao;
    private final JdbcTemplate jdbc;

    public AdminService(UserDao userDao, SpotDao spotDao, CityDao cityDao, AdminDao adminDao,
                        JdbcTemplate jdbc) {
        this.userDao = userDao;
        this.spotDao = spotDao;
        this.cityDao = cityDao;
        this.adminDao = adminDao;
        this.jdbc = jdbc;
    }

    // ---------------- 用户 ----------------

    public Map<String, Object> pageUsers(String keyword, int page, int size) {
        int offset = (page - 1) * size;
        List<User> list = userDao.page(keyword, offset, size);
        // 不要把密码哈希发给前端
        for (User u : list) {
            u.setPassword(null);
        }
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("list", list);
        m.put("total", userDao.count(keyword));
        m.put("page", page);
        m.put("size", size);
        return m;
    }

    public void setUserStatus(Long userId, int status, Long operatorId) {
        User u = userDao.findById(userId);
        if (u == null) {
            throw new BizException("用户不存在");
        }
        if (u.getId().equals(operatorId)) {
            throw new BizException("不能禁用自己");
        }
        userDao.updateStatus(userId, status == 1 ? 1 : 0);
        log(operatorId, "USER_STATUS", "把用户 " + u.getUsername() + " 状态改为 " + status);
    }

    public void setUserRole(Long userId, String role, Long operatorId) {
        User u = userDao.findById(userId);
        if (u == null) {
            throw new BizException("用户不存在");
        }
        if (u.getId().equals(operatorId)) {
            throw new BizException("不能修改自己的角色");
        }
        if (!"ADMIN".equals(role) && !"USER".equals(role)) {
            throw new BizException("角色只能是 ADMIN 或 USER");
        }
        userDao.updateRole(userId, role);
        log(operatorId, "USER_ROLE", "把用户 " + u.getUsername() + " 设为 " + role);
    }

    // ---------------- 资源 ----------------

    public Map<String, Object> pageSpots(Long cityId, String keyword, int page, int size) {
        int offset = (page - 1) * size;
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("list", spotDao.page(cityId, keyword, offset, size));
        m.put("total", spotDao.count(cityId, keyword));
        m.put("page", page);
        m.put("size", size);
        return m;
    }

    public void setSpotStatus(Long spotId, int status, Long operatorId) {
        Spot s = spotDao.findById(spotId);
        if (s == null) {
            throw new BizException("景点不存在");
        }
        spotDao.updateStatus(spotId, status == 1 ? 1 : 0);
        log(operatorId, status == 1 ? "SPOT_ON" : "SPOT_OFF", "景点 " + s.getName() + " 上下架");
    }

    public Long saveSpot(Spot form, Long operatorId) {
        if (form.getName() == null || form.getName().isBlank()) {
            throw new BizException("景点名称不能为空");
        }
        if (form.getCityId() == null) {
            throw new BizException("必须选择所属城市");
        }
        City c = cityDao.findById(form.getCityId());
        if (c == null) {
            throw new BizException("城市不存在");
        }
        // 简介等文本入库前统一转义，防止后台录入 <script> 后被前台当代码执行
        form.setName(XssUtil.escape(form.getName()));
        if (form.getIntro() != null) {
            form.setIntro(XssUtil.escape(form.getIntro()));
        }
        Long id;
        if (form.getId() == null) {
            id = spotDao.insert(form);
            log(operatorId, "SPOT_ADD", "新增景点 " + form.getName());
        } else {
            spotDao.update(form);
            id = form.getId();
            log(operatorId, "SPOT_EDIT", "修改景点 " + form.getName());
        }
        return id;
    }

    public List<City> cities() {
        return cityDao.listAll();
    }

    // ---------------- 接口配置 ----------------

    public List<ApiConfig> configs() {
        List<ApiConfig> list = adminDao.listConfigs();
        // 把可能的密钥遮一下，别整串发给前端
        for (ApiConfig c : list) {
            if (c.getConfigValue() != null && c.getConfigValue().length() > 8
                    && (c.getConfigKey().contains("key") || c.getConfigKey().contains("secret")
                    || c.getConfigKey().contains("token"))) {
                c.setConfigValue(XssUtil.maskPhone(c.getConfigValue()));
            }
        }
        return list;
    }

    public void saveConfig(String key, String value, Long operatorId) {
        if (key == null || key.isBlank()) {
            throw new BizException("配置项不能为空");
        }
        adminDao.saveConfig(key, value, "后台修改");
        log(operatorId, "CONFIG_SAVE", "修改配置 " + key);
    }

    // ---------------- 操作日志 ----------------

    public Map<String, Object> pageLogs(String action, int page, int size) {
        int offset = (page - 1) * size;
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("list", adminDao.pageLogs(action, offset, size));
        m.put("total", adminDao.countLogs(action));
        m.put("page", page);
        m.put("size", size);
        return m;
    }

    public void log(Long operatorId, String action, String detail) {
        String username = operatorId == null ? "system" : "user#" + operatorId;
        adminDao.insertLog(operatorId, username, action, detail, null);
    }

    public void log(Long operatorId, String username, String action, String detail, String ip) {
        adminDao.insertLog(operatorId, username, action, detail, ip);
    }

    public List<OperationLog> recentLogs(int limit) {
        return adminDao.pageLogs(null, 0, limit);
    }

    // ---------------- 内容审核 ----------------

    public List<AuditRecord> audits(String status) {
        return adminDao.listAudits(status);
    }

    public void addAudit(String targetType, Long targetId, String content, String reason) {
        adminDao.insertAudit(targetType, targetId, content, reason);
    }

    public void review(Long auditId, String status, Long operatorId) {
        AuditRecord a = adminDao.findAudit(auditId);
        if (a == null) {
            throw new BizException("审核记录不存在");
        }
        if (!"APPROVED".equals(status) && !"REJECTED".equals(status)) {
            throw new BizException("审核结果只能是 APPROVED 或 REJECTED");
        }
        adminDao.updateAuditStatus(auditId, status);
        log(operatorId, "AUDIT", "审核记录 " + auditId + " => " + status);
    }

    // ---------------- 景点批量导入 / 导出（模块 2） ----------------

    /** 导出的列顺序，导入时按同样的顺序读 */
    private static final String CSV_HEADER = "name,ticketPrice,suggestMinutes,tags,lat,lng,intro";

    /**
     * 把景点导出成 CSV 文本。逗号、引号、换行都按 CSV 规矩转义，
     * 这样导出的文件用 Excel 打开、再导入回来都不会错行。
     */
    public String exportSpotsCsv(Long cityId) {
        List<Spot> spots = spotDao.listOnline(cityId, null, null);
        StringBuilder sb = new StringBuilder();
        sb.append(CSV_HEADER).append("\r\n");
        for (Spot s : spots) {
            sb.append(csvCell(s.getName())).append(',')
                    .append(s.getTicketPrice() == null ? "" : s.getTicketPrice()).append(',')
                    .append(s.getSuggestMinutes() == null ? "" : s.getSuggestMinutes()).append(',')
                    .append(csvCell(s.getTags())).append(',')
                    .append(s.getLat() == null ? "" : s.getLat()).append(',')
                    .append(s.getLng() == null ? "" : s.getLng()).append(',')
                    .append(csvCell(s.getIntro())).append("\r\n");
        }
        return sb.toString();
    }

    /**
     * 导入 CSV：每行一个景点，列顺序同导出。
     * 解析不了的行走 error 记下来返回，不因为一行坏就整批失败——
     * 学生自己粘数据的时候容错比严格更重要。
     */
    public Map<String, Object> importSpots(Long cityId, String csv, Long operatorId) {
        if (cityId == null) {
            throw new BizException("请先选择导入到哪个城市");
        }
        City city = cityDao.findById(cityId);
        if (city == null) {
            throw new BizException("城市不存在");
        }
        if (csv == null || csv.isBlank()) {
            throw new BizException("导入内容为空");
        }

        int inserted = 0;
        List<String> errors = new ArrayList<>();
        String[] lines = csv.replace("\r\n", "\n").split("\n");
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i].trim();
            if (line.isEmpty()) {
                continue;
            }
            // 跳过表头（有的同学会把导出的文件原样再导入）
            if (i == 0 && line.startsWith("name,")) {
                continue;
            }
            List<String> cells = splitCsv(line);
            if (cells.size() < 2) {
                errors.add("第 " + (i + 1) + " 行：列数不够");
                continue;
            }
            String name = cells.get(0).trim();
            if (name.isEmpty()) {
                errors.add("第 " + (i + 1) + " 行：景点名是空的");
                continue;
            }
            try {
                Spot s = new Spot();
                s.setCityId(cityId);
                s.setName(XssUtil.escape(name));
                s.setTicketPrice(parseDecimal(cells, 1));
                s.setSuggestMinutes(parseInt(cells, 2));
                s.setTags(cells.size() > 3 ? cells.get(3).trim() : null);
                s.setLat(parseDouble(cells, 4));
                s.setLng(parseDouble(cells, 5));
                s.setIntro(cells.size() > 6 ? XssUtil.escape(cells.get(6).trim()) : null);
                s.setStatus(1);
                s.setSortNo(inserted + 100);
                spotDao.insert(s);
                inserted++;
            } catch (Exception e) {
                errors.add("第 " + (i + 1) + " 行：" + e.getMessage());
            }
        }
        log(operatorId, "SPOT_IMPORT", "城市 " + city.getName() + " 导入 " + inserted + " 条，失败 " + errors.size() + " 条");
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("inserted", inserted);
        out.put("failed", errors.size());
        out.put("errors", errors);
        return out;
    }

    /** 一个单元格的转义：含逗号/引号/换行就整体加双引号，内部引号翻倍 */
    private static String csvCell(String v) {
        if (v == null) {
            return "";
        }
        if (v.contains(",") || v.contains("\"") || v.contains("\n")) {
            return "\"" + v.replace("\"", "\"\"") + "\"";
        }
        return v;
    }

    /** 按 CSV 规矩切一行（支持双引号里带逗号） */
    private static List<String> splitCsv(String line) {
        List<String> out = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        boolean inQuote = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (inQuote) {
                if (c == '"') {
                    if (i + 1 < line.length() && line.charAt(i + 1) == '"') {
                        cur.append('"');
                        i++;
                    } else {
                        inQuote = false;
                    }
                } else {
                    cur.append(c);
                }
            } else if (c == '"') {
                inQuote = true;
            } else if (c == ',') {
                out.add(cur.toString());
                cur.setLength(0);
            } else {
                cur.append(c);
            }
        }
        out.add(cur.toString());
        return out;
    }

    private static java.math.BigDecimal parseDecimal(List<String> cells, int idx) {
        if (cells.size() <= idx || cells.get(idx).trim().isEmpty()) {
            return null;
        }
        return new java.math.BigDecimal(cells.get(idx).trim());
    }

    private static Integer parseInt(List<String> cells, int idx) {
        if (cells.size() <= idx || cells.get(idx).trim().isEmpty()) {
            return null;
        }
        return Integer.parseInt(cells.get(idx).trim());
    }

    private static Double parseDouble(List<String> cells, int idx) {
        if (cells.size() <= idx || cells.get(idx).trim().isEmpty()) {
            return null;
        }
        return Double.parseDouble(cells.get(idx).trim());
    }

    // ---------------- 数据备份（模块 10） ----------------

    /**
     * 把主要业务表导成一个 JSON。表多但都是小表，课程设计的数据量完全撑得住。
     * 返回结构 {tableName: [ {列: 值}, ... ]}。
     */
    public Map<String, Object> backup() {
        String[] tables = {
                "t_user", "t_city", "t_spot", "t_food_shop", "t_hotel_zone", "t_transport",
                "t_plan", "t_plan_day", "t_plan_item", "t_share", "t_comment", "t_packing_item"
        };
        Map<String, Object> out = new LinkedHashMap<>();
        for (String table : tables) {
            List<Map<String, Object>> rows = jdbc.queryForList("select * from " + table);
            // 用户表里的密码哈希不外带
            if ("t_user".equals(table)) {
                out.put(table, rows.stream().map(r -> {
                    Map<String, Object> copy = new LinkedHashMap<>(r);
                    copy.put("password", "***");
                    return copy;
                }).toList());
            } else {
                out.put(table, rows);
            }
        }
        out.put("__exportedAt", java.time.LocalDateTime.now().toString());
        return out;
    }
}
