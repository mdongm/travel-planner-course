package com.travel.controller;

import com.travel.common.AuthContext;
import com.travel.common.RequireLogin;
import com.travel.common.Result;
import com.travel.model.PackingItem;
import com.travel.model.PackingTemplate;
import com.travel.service.PackingService;
import com.travel.service.PlanService;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 打包清单（模块 6）。
 */
@RestController
@RequestMapping("/api")
@RequireLogin
public class PackingController {

    private final PackingService packingService;
    private final PlanService planService;

    public PackingController(PackingService packingService, PlanService planService) {
        this.packingService = packingService;
        this.planService = planService;
    }

    @GetMapping("/plans/{id}/packing")
    public Result<Map<String, Object>> list(@PathVariable Long id) {
        planService.requireReadable(id, AuthContext.userId());
        return Result.ok(Map.of(
                "items", packingService.list(id),
                "progress", packingService.progress(id)));
    }

    /** 一键生成清单 */
    @PostMapping("/plans/{id}/packing/generate")
    public Result<List<PackingItem>> generate(@PathVariable Long id) {
        planService.requireEditable(id, AuthContext.userId());
        return Result.ok(packingService.generate(id, AuthContext.userId()));
    }

    @PostMapping("/packing/{itemId}/toggle")
    public Result<Void> toggle(@PathVariable Long itemId, @RequestBody Map<String, Object> body) {
        int checked = com.travel.common.Values.truthy(body.get("checked")) ? 1 : 0;
        packingService.toggle(itemId, AuthContext.userId(), checked);
        return Result.ok();
    }

    @PostMapping("/plans/{id}/packing/add")
    public Result<Void> add(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        planService.requireEditable(id, AuthContext.userId());
        packingService.add(id, AuthContext.userId(),
                body.get("category") == null ? null : String.valueOf(body.get("category")),
                body.get("name") == null ? null : String.valueOf(body.get("name")));
        return Result.ok();
    }

    @DeleteMapping("/packing/{itemId}")
    public Result<Void> remove(@PathVariable Long itemId) {
        packingService.remove(itemId, AuthContext.userId());
        return Result.ok();
    }

    @PostMapping("/plans/{id}/packing/template")
    public Result<Void> saveTemplate(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        planService.requireEditable(id, AuthContext.userId());
        packingService.saveTemplate(id, AuthContext.userId(),
                body.get("name") == null ? null : String.valueOf(body.get("name")));
        return Result.ok();
    }

    @GetMapping("/packing/templates")
    public Result<List<PackingTemplate>> templates() {
        return Result.ok(packingService.templates(AuthContext.userId()));
    }

    @PostMapping("/plans/{id}/packing/apply")
    public Result<Void> apply(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        planService.requireEditable(id, AuthContext.userId());
        packingService.applyTemplate(id, AuthContext.userId(), Long.valueOf(String.valueOf(body.get("templateId"))));
        return Result.ok();
    }
}
