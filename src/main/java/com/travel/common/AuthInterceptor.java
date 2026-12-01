package com.travel.common;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * 登录 / 权限拦截器。
 * 每个请求进来时：
 *   1. 从 session 里取出登录用户，放进 AuthContext，方便 Service 使用；
 *   2. 看 Controller 方法上有没有 @RequireLogin / @RequireRole，没有登录或角色不对就拦下。
 */
public class AuthInterceptor implements HandlerInterceptor {

    /** session 里保存用户的 key */
    public static final String SESSION_USER = "loginUser";

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        // 先恢复登录状态
        HttpSession session = request.getSession(false);
        if (session != null) {
            Object user = session.getAttribute(SESSION_USER);
            if (user instanceof LoginUser loginUser) {
                AuthContext.set(loginUser);
            }
        }

        // 不是 Controller 方法（比如静态资源）就不用检查
        if (!(handler instanceof HandlerMethod handlerMethod)) {
            return true;
        }

        LoginUser current = AuthContext.get();

        // ---- 检查 @RequireLogin ----
        boolean needLogin = handlerMethod.hasMethodAnnotation(RequireLogin.class)
                || handlerMethod.getBeanType().isAnnotationPresent(RequireLogin.class);
        if (needLogin && current == null) {
            // 拦下之前先清掉线程里的用户，否则 afterCompletion 不会执行（只在 preHandle 返回 true 时才执行），
            // 线程被复用时下一个请求会带着上一个人的身份。
            AuthContext.clear();
            writeJson(response, 2000, "请先登录");
            return false;
        }

        // ---- 检查 @RequireRole ----
        RequireRole roleAnno = handlerMethod.getMethodAnnotation(RequireRole.class);
        if (roleAnno == null) {
            roleAnno = handlerMethod.getBeanType().getAnnotation(RequireRole.class);
        }
        if (roleAnno != null) {
            if (current == null) {
                AuthContext.clear();
                writeJson(response, 2000, "请先登录");
                return false;
            }
            boolean allow = false;
            for (String role : roleAnno.value()) {
                if (role.equals(current.getRole())) {
                    allow = true;
                    break;
                }
            }
            if (!allow) {
                AuthContext.clear();
                writeJson(response, 3000, "没有权限执行该操作");
                return false;
            }
        }
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
        // 请求结束一定要清掉，否则线程复用时会把上一个用户带进下一个请求
        AuthContext.clear();
    }

    private void writeJson(HttpServletResponse response, int code, String message) throws Exception {
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write("{\"code\":" + code + ",\"message\":\"" + message + "\",\"data\":null}");
    }
}
