package com.travel.common;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * CSRF 防护拦截器。
 *
 * 原理：浏览器会自动带上网站的 Cookie，所以别的网站只要骗你点一下，
 * 就能借你的登录状态发请求（跨站请求伪造）。防法是：除了 GET（只读），
 * 其它请求都必须带一个只有本站页面知道的令牌 X-CSRF-Token。
 *
 * 令牌在第一次打开页面时通过 GET /api/auth/csrf 领取，存在 session 里。
 */
public class CsrfInterceptor implements HandlerInterceptor {

    public static final String SESSION_TOKEN = "csrfToken";
    public static final String HEADER_NAME = "X-CSRF-Token";

    /**
     * 只有「领取令牌」本身不用带令牌——否则第一次就没法开始。
     * 登录、注册同样要带：页面打开时会先 GET /api/auth/csrf 领一个，
     * 之后所有 POST 都带上它。这样才能真正拦住跨站伪造的登录请求。
     */
    private static final String[] WHITE_LIST = {
            "/api/auth/csrf"
    };

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        String method = request.getMethod();

        // GET 只是读取数据，不会改东西，放行
        if ("GET".equalsIgnoreCase(method) || "HEAD".equalsIgnoreCase(method) || "OPTIONS".equalsIgnoreCase(method)) {
            return true;
        }

        String uri = request.getRequestURI();
        for (String white : WHITE_LIST) {
            if (white.equals(uri)) {
                return true;
            }
        }

        HttpSession session = request.getSession(false);
        String sessionToken = session == null ? null : (String) session.getAttribute(SESSION_TOKEN);
        String requestToken = request.getHeader(HEADER_NAME);

        if (sessionToken == null || !sessionToken.equals(requestToken)) {
            response.setStatus(200);
            response.setContentType("application/json;charset=UTF-8");
            response.getWriter().write("{\"code\":4003,\"message\":\"CSRF 令牌校验失败，请刷新页面重试\",\"data\":null}");
            return false;
        }
        return true;
    }
}
