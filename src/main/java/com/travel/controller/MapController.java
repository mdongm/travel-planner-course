package com.travel.controller;

import com.travel.common.AuthContext;
import com.travel.common.RequireLogin;
import com.travel.common.Result;
import com.travel.service.MapService;
import com.travel.service.PlanService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 地图与路线（模块 8）。返回点位和线段，前端画 SVG。
 */
@RestController
@RequestMapping("/api")
@RequireLogin
public class MapController {

    private final MapService mapService;
    private final PlanService planService;

    public MapController(MapService mapService, PlanService planService) {
        this.mapService = mapService;
        this.planService = planService;
    }

    @GetMapping("/plans/{id}/map")
    public Result<Map<String, Object>> route(@PathVariable Long id) {
        planService.requireReadable(id, AuthContext.userId());
        return Result.ok(mapService.route(id));
    }
}
