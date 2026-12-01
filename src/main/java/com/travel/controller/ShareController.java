package com.travel.controller;

import com.travel.common.AuthContext;
import com.travel.common.RequireLogin;
import com.travel.common.Result;
import com.travel.model.Comment;
import com.travel.model.Plan;
import com.travel.model.PlanMember;
import com.travel.model.Share;
import com.travel.service.PlanService;
import com.travel.service.ShareService;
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
 * 分享与协作（模块 7）。
 *
 * <p>注意：{@code GET /api/share/{token}} 故意不要求登录——游客拿到链接就能看，
 * 这正是「只读分享」的意义。但它只返回数据，任何写操作都走带登录校验的接口。</p>
 */
@RestController
@RequestMapping("/api")
public class ShareController {

    private final ShareService shareService;
    private final PlanService planService;

    public ShareController(ShareService shareService, PlanService planService) {
        this.shareService = shareService;
        this.planService = planService;
    }

    /** 通过分享链接只读查看（不需要登录） */
    @GetMapping("/share/{token}")
    public Result<Map<String, Object>> viewByToken(@PathVariable String token) {
        Plan plan = planService.readByToken(token);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("plan", plan);
        data.put("detail", planService.detail(plan.getId()));
        data.put("readonly", true);
        return Result.ok(data);
    }

    /** 通过可编辑链接加入协作（要登录） */
    @PostMapping("/share/{token}/join")
    @RequireLogin
    public Result<Map<String, Object>> join(@PathVariable String token) {
        Plan plan = shareService.joinByToken(token, AuthContext.userId());
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("planId", plan.getId());
        data.put("message", "已加入协作，现在可以编辑这个行程了");
        return Result.ok(data);
    }

    @GetMapping("/plans/{id}/shares")
    @RequireLogin
    public Result<List<Share>> shares(@PathVariable Long id) {
        return Result.ok(shareService.listShares(id, AuthContext.userId()));
    }

    @PostMapping("/plans/{id}/shares")
    @RequireLogin
    public Result<Share> createShare(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        String permission = body.get("permission") == null ? "READ" : String.valueOf(body.get("permission"));
        int expireDays = body.get("expireDays") == null ? 7 : Integer.parseInt(String.valueOf(body.get("expireDays")));
        return Result.ok(shareService.createShare(id, AuthContext.userId(), permission, expireDays));
    }

    @PostMapping("/shares/{shareId}/disable")
    @RequireLogin
    public Result<Void> disable(@PathVariable Long shareId) {
        shareService.disableShare(shareId, AuthContext.userId());
        return Result.ok();
    }

    @GetMapping("/plans/{id}/members")
    @RequireLogin
    public Result<List<PlanMember>> members(@PathVariable Long id) {
        planService.requireReadable(id, AuthContext.userId());
        return Result.ok(shareService.members(id));
    }

    @PostMapping("/plans/{id}/leave")
    @RequireLogin
    public Result<Void> leave(@PathVariable Long id) {
        shareService.leave(id, AuthContext.userId());
        return Result.ok();
    }

    // ---------------- 留言 ----------------

    @GetMapping("/plans/{id}/comments")
    @RequireLogin
    public Result<List<Comment>> comments(@PathVariable Long id) {
        planService.requireReadable(id, AuthContext.userId());
        return Result.ok(shareService.listComments(id));
    }

    @PostMapping("/plans/{id}/comments")
    @RequireLogin
    public Result<Comment> addComment(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        planService.requireReadable(id, AuthContext.userId());
        return Result.ok(shareService.addComment(id, AuthContext.userId(),
                body.get("content") == null ? null : String.valueOf(body.get("content"))));
    }

    @DeleteMapping("/comments/{commentId}")
    @RequireLogin
    public Result<Void> deleteComment(@PathVariable Long commentId) {
        shareService.deleteComment(commentId, AuthContext.userId());
        return Result.ok();
    }
}
