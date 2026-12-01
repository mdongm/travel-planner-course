package com.travel.controller;

import com.travel.common.AuthContext;
import com.travel.common.RequireLogin;
import com.travel.common.Result;
import com.travel.service.FoodService;
import com.travel.service.PlanService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 美食清单与出行贴士（模块 5）。
 */
@RestController
@RequestMapping("/api")
@RequireLogin
public class FoodController {

    private final FoodService foodService;
    private final PlanService planService;

    public FoodController(FoodService foodService, PlanService planService) {
        this.foodService = foodService;
        this.planService = planService;
    }

    /** 按行程生成美食清单 */
    @GetMapping("/plans/{id}/foods")
    public Result<Map<String, Object>> foods(@PathVariable Long id) {
        planService.requireReadable(id, AuthContext.userId());
        return Result.ok(foodService.foodList(id));
    }

    /** 出行贴士：天气、穿衣、交通卡、门票预约、习俗、安全 */
    @GetMapping("/plans/{id}/tips")
    public Result<Map<String, Object>> tips(@PathVariable Long id) {
        planService.requireReadable(id, AuthContext.userId());
        return Result.ok(foodService.tips(id));
    }

    /** 附近的店（给「换一家」用） */
    @GetMapping("/foods/nearby")
    public Result<List<Map<String, Object>>> nearby(@RequestParam Long cityId,
                                                    @RequestParam double lat,
                                                    @RequestParam double lng,
                                                    @RequestParam(defaultValue = "5") int limit) {
        return Result.ok(foodService.nearby(cityId, lat, lng, limit));
    }
}
