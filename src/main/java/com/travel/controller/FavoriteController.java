package com.travel.controller;

import com.travel.common.AuthContext;
import com.travel.common.BizException;
import com.travel.common.RequireLogin;
import com.travel.common.Result;
import com.travel.dao.PlanDao;
import com.travel.dao.SpotDao;
import com.travel.dao.StatsDao;
import com.travel.model.Favorite;
import com.travel.model.Plan;
import com.travel.model.Spot;
import com.travel.service.StatsService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 收藏（模块 1 的「收藏」、模块 4 的方案收藏都用这一套）。
 *
 * <p>一条收藏只记「谁 / 收藏了什么类型 / 哪个 id」，
 * 名字是查的时候现拼的，所以景点改名、方案改标题都不会对不上。</p>
 */
@RestController
@RequestMapping("/api/favorites")
@RequireLogin
public class FavoriteController {

    private final StatsDao statsDao;
    private final SpotDao spotDao;
    private final PlanDao planDao;
    private final StatsService statsService;

    public FavoriteController(StatsDao statsDao, SpotDao spotDao, PlanDao planDao, StatsService statsService) {
        this.statsDao = statsDao;
        this.spotDao = spotDao;
        this.planDao = planDao;
        this.statsService = statsService;
    }

    /** 我的收藏；type 可以不传，不传就是全部（SPOT / PLAN） */
    @GetMapping
    public Result<List<Map<String, Object>>> list(@RequestParam(required = false) String type) {
        Long userId = AuthContext.userId();
        List<Favorite> favorites = statsDao.listFavorites(userId, type);
        List<Map<String, Object>> out = new ArrayList<>();
        for (Favorite f : favorites) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", f.getId());
            row.put("targetType", f.getTargetType());
            row.put("targetId", f.getTargetId());
            row.put("createdAt", f.getCreatedAt());
            row.put("name", nameOf(f.getTargetType(), f.getTargetId()));
            out.add(row);
        }
        return Result.ok(out);
    }

    /** 收藏 / 取消收藏：同一个接口，点一下切换 */
    @PostMapping
    public Result<Map<String, Object>> toggle(@RequestBody Map<String, Object> body) {
        Long userId = AuthContext.userId();
        Object typeObj = body.get("targetType");
        Object idObj = body.get("targetId");
        if (typeObj == null || idObj == null) {
            throw new BizException("缺少 targetType 或 targetId");
        }
        String type = String.valueOf(typeObj);
        if (!"SPOT".equals(type) && !"PLAN".equals(type)) {
            throw new BizException("只能收藏景点（SPOT）或方案（PLAN）");
        }
        Long targetId;
        try {
            targetId = Long.valueOf(String.valueOf(idObj));
        } catch (NumberFormatException e) {
            throw new BizException("targetId 不是数字");
        }

        boolean favorited;
        if (statsDao.existsFavorite(userId, type, targetId)) {
            statsDao.deleteFavorite(userId, type, targetId);
            favorited = false;
        } else {
            // 收藏一个不存在的景点/方案没有意义，先查一下
            boolean exists = "SPOT".equals(type)
                    ? spotDao.findById(targetId) != null
                    : planDao.findById(targetId) != null;
            if (!exists) {
                throw new BizException("要收藏的内容不存在（可能已经被删掉了）");
            }
            Favorite f = new Favorite();
            f.setUserId(userId);
            f.setTargetType(type);
            f.setTargetId(targetId);
            statsDao.insertFavorite(f);
            statsService.record("FAVORITE", targetId, userId);
            favorited = true;
        }
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("favorited", favorited);
        return Result.ok(data);
    }

    /** 某个资源我有没有收藏（页面打开时问一次，决定按钮显示「收藏」还是「已收藏」） */
    @GetMapping("/check")
    public Result<Map<String, Object>> check(@RequestParam String targetType, @RequestParam Long targetId) {
        boolean on = statsDao.existsFavorite(AuthContext.userId(), targetType, targetId);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("favorited", on);
        return Result.ok(data);
    }

    /** 收藏的是什么东西，现查一个名字出来 */
    private String nameOf(String type, Long targetId) {
        if ("SPOT".equals(type)) {
            Spot s = spotDao.findById(targetId);
            return s == null ? "（景点已删除）" : s.getName();
        }
        if ("PLAN".equals(type)) {
            Plan p = planDao.findById(targetId);
            return p == null ? "（方案已删除）" : p.getTitle();
        }
        return "未知资源";
    }
}
