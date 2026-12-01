package com.travel.controller;

import com.travel.common.AuthInterceptor;
import com.travel.common.CsrfInterceptor;
import com.travel.common.LoginUser;
import com.travel.common.Result;
import com.travel.model.User;
import com.travel.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 注册 / 登录 / 当前用户（模块 1）。
 *
 * <p>会话安全做了两件事，答辩时可以讲：</p>
 * <ol>
 *   <li>登录成功后换一个全新的 session（防「会话固定攻击」），旧的 session 直接失效；</li>
 *   <li>换 session 后重新发一个 CSRF 令牌，前端拿到后更新。</li>
 * </ol>
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    /** 打开任何一个页面时先调这个，领 CSRF 令牌 */
    @GetMapping("/csrf")
    public Result<Map<String, String>> csrf(HttpServletRequest request) {
        HttpSession session = request.getSession(true);
        String token = (String) session.getAttribute(CsrfInterceptor.SESSION_TOKEN);
        if (token == null) {
            token = UUID.randomUUID().toString().replace("-", "");
            session.setAttribute(CsrfInterceptor.SESSION_TOKEN, token);
        }
        Map<String, String> data = new HashMap<>();
        data.put("token", token);
        return Result.ok(data);
    }

    @PostMapping("/register")
    public Result<Map<String, Object>> register(@RequestBody Map<String, String> body, HttpServletRequest request) {
        User u = authService.register(body.get("username"), body.get("password"),
                body.get("nickname"), body.get("email"), body.get("phone"));
        return Result.ok(afterLogin(u, request));
    }

    @PostMapping("/login")
    public Result<Map<String, Object>> login(@RequestBody Map<String, String> body, HttpServletRequest request) {
        User u = authService.login(body.get("username"), body.get("password"));
        return Result.ok(afterLogin(u, request));
    }

    /**
     * 登录后的统一处理：
     * 1) 把旧 session 作废（防会话固定）；
     * 2) 建新 session 放进登录用户；
     * 3) 生成新的 CSRF 令牌一起返回。
     */
    private Map<String, Object> afterLogin(User u, HttpServletRequest request) {
        HttpSession old = request.getSession(false);
        if (old != null) {
            old.invalidate();
        }
        HttpSession session = request.getSession(true);
        LoginUser lu = new LoginUser(u.getId(), u.getUsername(), u.getNickname(), u.getRole());
        session.setAttribute(AuthInterceptor.SESSION_USER, lu);
        String token = UUID.randomUUID().toString().replace("-", "");
        session.setAttribute(CsrfInterceptor.SESSION_TOKEN, token);

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("user", lu);
        data.put("csrfToken", token);
        return data;
    }

    @PostMapping("/logout")
    public Result<Void> logout(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
        return Result.ok();
    }

    /** 当前登录用户，没登录返回 data=null（前端据此显示「登录/注册」） */
    @GetMapping("/me")
    public Result<Map<String, Object>> me(HttpSession session) {
        Map<String, Object> data = new LinkedHashMap<>();
        Object user = session == null ? null : session.getAttribute(AuthInterceptor.SESSION_USER);
        data.put("user", user);
        return Result.ok(data);
    }

    /** 个人资料：带登录校验 */
    @PostMapping("/profile")
    public Result<Void> updateProfile(@RequestBody User form) {
        LoginUser me = com.travel.common.AuthContext.require();
        authService.updateProfile(me.getId(), form);
        return Result.ok();
    }

    @PostMapping("/password")
    public Result<Void> changePassword(@RequestBody Map<String, String> body) {
        LoginUser me = com.travel.common.AuthContext.require();
        authService.changePassword(me.getId(), body.get("oldPassword"), body.get("newPassword"));
        return Result.ok();
    }

    /** 详情：查看自己的完整资料（偏好标签这些） */
    @GetMapping("/profile")
    public Result<User> profile() {
        LoginUser me = com.travel.common.AuthContext.require();
        User u = authService.getById(me.getId());
        u.setPassword(null);
        return Result.ok(u);
    }
}
