package com.travel.controller;

import com.travel.common.AuthContext;
import com.travel.common.RequireRole;
import com.travel.common.Result;
import com.travel.model.ApiConfig;
import com.travel.model.AuditRecord;
import com.travel.model.City;
import com.travel.model.OperationLog;
import com.travel.model.Spot;
import com.travel.service.AdminService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 平台管理员后台（模块 10）。
 *
 * <p>整个类上标了 {@code @RequireRole("ADMIN")}，普通用户访问会直接收到
 * {@code {code:3000, message:"没有权限执行该操作"}}——这一条是验收清单里的必测项。</p>
 */
@RestController
@RequestMapping("/api/admin")
@RequireRole("ADMIN")
public class AdminController {

    private final AdminService adminService;
    private final com.travel.service.WeatherClient weatherClient;

    public AdminController(AdminService adminService,
                           com.travel.service.WeatherClient weatherClient) {
        this.adminService = adminService;
        this.weatherClient = weatherClient;
    }

    // ---------------- 用户管理 ----------------

    @GetMapping("/users")
    public Result<Map<String, Object>> users(@RequestParam(required = false) String keyword,
                                             @RequestParam(defaultValue = "1") int page,
                                             @RequestParam(defaultValue = "10") int size) {
        return Result.ok(adminService.pageUsers(keyword, page, size));
    }

    @PostMapping("/users/{id}/status")
    public Result<Void> setStatus(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        int status = com.travel.common.Values.truthy(body.get("enabled")) ? 1 : 0;
        adminService.setUserStatus(id, status, AuthContext.userId());
        return Result.ok();
    }

    @PostMapping("/users/{id}/role")
    public Result<Void> setRole(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        adminService.setUserRole(id, String.valueOf(body.get("role")), AuthContext.userId());
        return Result.ok();
    }

    // ---------------- 资源管理 ----------------

    @GetMapping("/spots")
    public Result<Map<String, Object>> spots(@RequestParam(required = false) Long cityId,
                                             @RequestParam(required = false) String keyword,
                                             @RequestParam(defaultValue = "1") int page,
                                             @RequestParam(defaultValue = "10") int size) {
        return Result.ok(adminService.pageSpots(cityId, keyword, page, size));
    }

    @PostMapping("/spots")
    public Result<Long> saveSpot(@RequestBody Spot form) {
        return Result.ok(adminService.saveSpot(form, AuthContext.userId()));
    }

    @PostMapping("/spots/{id}/status")
    public Result<Void> setSpotStatus(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        int status = com.travel.common.Values.truthy(body.get("enabled")) ? 1 : 0;
        adminService.setSpotStatus(id, status, AuthContext.userId());
        return Result.ok();
    }

    @GetMapping("/cities")
    public Result<List<City>> cities() {
        return Result.ok(adminService.cities());
    }

    // ---------------- 配置 ----------------

    @GetMapping("/configs")
    public Result<List<ApiConfig>> configs() {
        return Result.ok(adminService.configs());
    }

    @PostMapping("/configs")
    public Result<Void> saveConfig(@RequestBody Map<String, Object> body) {
        adminService.saveConfig(String.valueOf(body.get("key")),
                String.valueOf(body.get("value")), AuthContext.userId());
        return Result.ok();
    }

    // ---------------- 日志 ----------------

    @GetMapping("/logs")
    public Result<Map<String, Object>> logs(@RequestParam(required = false) String action,
                                            @RequestParam(defaultValue = "1") int page,
                                            @RequestParam(defaultValue = "20") int size) {
        return Result.ok(adminService.pageLogs(action, page, size));
    }

    @GetMapping("/logs/recent")
    public Result<List<OperationLog>> recentLogs() {
        return Result.ok(adminService.recentLogs(20));
    }

    // ---------------- 景点批量导入 / 导出（模块 2） ----------------

    /** 导出的 CSV 用 text/csv 回，前端直接当文件下载 */
    @GetMapping("/spots/export")
    public org.springframework.http.ResponseEntity<byte[]> exportSpots(
            @RequestParam(required = false) Long cityId) {
        String csv = adminService.exportSpotsCsv(cityId);
        byte[] body = ("\ufeff" + csv).getBytes(java.nio.charset.StandardCharsets.UTF_8);
        return org.springframework.http.ResponseEntity.ok()
                .header("Content-Disposition", "attachment; filename=\"spots.csv\"")
                .header("Content-Type", "text/csv; charset=UTF-8")
                .body(body);
    }

    @PostMapping("/spots/import")
    public Result<Map<String, Object>> importSpots(@RequestBody Map<String, Object> body) {
        Object cid = body.get("cityId");
        if (cid == null) {
            throw new com.travel.common.BizException("请先选择导入到哪个城市");
        }
        Long cityId = Long.valueOf(String.valueOf(cid));
        String csv = body.get("csv") == null ? "" : String.valueOf(body.get("csv"));
        return Result.ok(adminService.importSpots(cityId, csv, AuthContext.userId()));
    }

    // ---------------- 数据备份（模块 10） ----------------

    /** 外部接口今天用了多少额度（模块 10 的「调用额度管理」） */
    @GetMapping("/quota")
    public Result<Map<String, Object>> quota() {
        return Result.ok(weatherClient.quotaStatus());
    }

    @GetMapping("/backup")
    public Result<Map<String, Object>> backup() {
        return Result.ok(adminService.backup());
    }

    // ---------------- 内容审核 ----------------

    @GetMapping("/audits")
    public Result<List<AuditRecord>> audits(@RequestParam(required = false) String status) {
        return Result.ok(adminService.audits(status));
    }

    @PostMapping("/audits/{id}/review")
    public Result<Void> review(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        adminService.review(id, String.valueOf(body.get("status")), AuthContext.userId());
        return Result.ok();
    }
}
