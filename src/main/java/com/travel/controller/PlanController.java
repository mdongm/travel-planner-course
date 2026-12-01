package com.travel.controller;

import com.travel.common.AuthContext;
import com.travel.common.RequireLogin;
import com.travel.common.Result;
import com.travel.model.Plan;
import com.travel.model.PlanVersion;
import com.travel.service.ItineraryGenerator;
import com.travel.service.PlanService;
import com.travel.service.StatsService;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 行程生成与管理（模块 3 + 4 + 7 的版本部分）。
 * 这个类里的接口全部要求登录，且只能操作自己的（或被邀请协作的）行程。
 */
@RestController
@RequestMapping("/api/plans")
@RequireLogin
public class PlanController {

    private final PlanService planService;
    private final StatsService statsService;

    public PlanController(PlanService planService, StatsService statsService) {
        this.planService = planService;
        this.statsService = statsService;
    }

    /** 我的行程列表 */
    @GetMapping("/mine")
    public Result<List<Plan>> mine() {
        return Result.ok(planService.listMine(AuthContext.userId()));
    }

    /** 行程评价列表（模块 9：收集行程评价与反馈） */
    @GetMapping("/{id}/feedback")
    public Result<List<Map<String, Object>>> feedbackList(@PathVariable Long id) {
        Long userId = AuthContext.userId();
        planService.requireReadable(id, userId);
        return Result.ok(statsService.feedbackOfPlan(id));
    }

    @PostMapping("/{id}/feedback")
    public Result<Void> submitFeedback(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        Long userId = AuthContext.userId();
        planService.requireReadable(id, userId);
        Integer rating = body.get("rating") == null ? null : Integer.valueOf(String.valueOf(body.get("rating")));
        String content = body.get("content") == null ? "" : String.valueOf(body.get("content"));
        statsService.submitFeedback(id, userId, rating, content);
        return Result.ok();
    }

    /** 一次算三个候选方案：只算不存，用户挑中哪个再调 /generate */
    @PostMapping("/candidates")
    public Result<List<Map<String, Object>>> candidates(
            @RequestBody ItineraryGenerator.GenerateRequest req) {
        return Result.ok(planService.candidates(req));
    }

    /** 生成：把页面表单转成 GenerateRequest 交给算法 */
    @PostMapping("/generate")
    public Result<Map<String, Object>> generate(@RequestBody ItineraryGenerator.GenerateRequest req) {
        Long userId = AuthContext.userId();
        Plan plan = planService.generate(userId, req);
        statsService.record("GENERATE", plan.getId(), userId);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("planId", plan.getId());
        data.put("plan", plan);
        return Result.ok(data);
    }

    /** 行程详情：方案头 + 每天 + 条目 + 冲突提示 */
    @GetMapping("/{id}")
    public Result<Map<String, Object>> detail(@PathVariable Long id) {
        planService.requireReadable(id, AuthContext.userId());
        return Result.ok(planService.detail(id));
    }

    @PostMapping("/{id}/basic")
    public Result<Void> updateBasic(@PathVariable Long id, @RequestBody Plan form) {
        planService.updateBasic(id, AuthContext.userId(), form);
        return Result.ok();
    }

    @PostMapping("/{id}/items/{itemId}/move")
    public Result<Void> move(@PathVariable Long id, @PathVariable Long itemId, @RequestBody Map<String, Object> body) {
        int day = toInt(body.get("dayIndex"), 1);
        int seq = toInt(body.get("seq"), 1);
        planService.moveItem(itemId, AuthContext.userId(), day, seq);
        return Result.ok();
    }

    @PostMapping("/{id}/items/{itemId}/lock")
    public Result<Void> lock(@PathVariable Long id, @PathVariable Long itemId, @RequestBody Map<String, Object> body) {
        // 前端传 true/false，但脚本或别的客户端可能传 1/0、"true"，这几种都认
        Object v = body.get("locked");
        boolean locked = com.travel.common.Values.truthy(v);
        planService.setLocked(itemId, AuthContext.userId(), locked);
        return Result.ok();
    }

    @DeleteMapping("/{id}/items/{itemId}")
    public Result<Void> deleteItem(@PathVariable Long id, @PathVariable Long itemId) {
        planService.deleteItem(itemId, AuthContext.userId());
        return Result.ok();
    }

    @PostMapping("/{id}/items/add")
    public Result<Void> addSpot(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        Long spotId = toLong(body.get("spotId"));
        int day = toInt(body.get("dayIndex"), 1);
        planService.addSpot(id, AuthContext.userId(), spotId, day);
        return Result.ok();
    }

    @PostMapping("/{id}/items/{itemId}/replace")
    public Result<Void> replace(@PathVariable Long id, @PathVariable Long itemId, @RequestBody Map<String, Object> body) {
        planService.replaceItem(itemId, AuthContext.userId(), toLong(body.get("spotId")));
        return Result.ok();
    }

    /** 调整某个景点的游玩时长（分钟），当天后面的时间会顺延 */
    @PostMapping("/{id}/items/{itemId}/duration")
    public Result<Void> duration(@PathVariable Long id, @PathVariable Long itemId,
                                 @RequestBody Map<String, Object> body) {
        planService.setDuration(itemId, AuthContext.userId(), toInt(body.get("minutes"), 90));
        return Result.ok();
    }

    /** 锁定部分节点后重新生成：锁住的留，其余按偏好重挑 */
    @PostMapping("/{id}/regenerate")
    public Result<Void> regenerate(@PathVariable Long id) {
        planService.regenerate(id, AuthContext.userId());
        return Result.ok();
    }

    /** 手动触发一次预算重算 */
    @PostMapping("/{id}/budget/recalc")
    public Result<Plan> recalc(@PathVariable Long id) {
        return Result.ok(planService.recalcBudget(id, AuthContext.userId()));
    }

    /** 保存一个历史版本 */
    @PostMapping("/{id}/versions")
    public Result<Void> saveVersion(@PathVariable Long id) {
        Long userId = AuthContext.userId();
        planService.requireEditable(id, userId);
        planService.saveSnapshot(id, userId, "手动保存");
        return Result.ok();
    }

    @GetMapping("/{id}/versions")
    public Result<List<PlanVersion>> versions(@PathVariable Long id) {
        planService.requireReadable(id, AuthContext.userId());
        return Result.ok(planService.listVersions(id));
    }

    @PostMapping("/{id}/versions/{versionId}/restore")
    public Result<Void> restore(@PathVariable Long id, @PathVariable Long versionId) {
        planService.restoreVersion(id, AuthContext.userId(), versionId);
        return Result.ok();
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        planService.deletePlan(id, AuthContext.userId());
        return Result.ok();
    }

    private static int toInt(Object o, int def) {
        if (o == null) {
            return def;
        }
        try {
            return Integer.parseInt(String.valueOf(o));
        } catch (NumberFormatException e) {
            return def;
        }
    }

    private static Long toLong(Object o) {
        if (o == null) {
            return null;
        }
        try {
            return Long.parseLong(String.valueOf(o));
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
