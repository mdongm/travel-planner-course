package com.travel.common;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.method.HandlerMethod;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 拦截器最容易出问题的地方是「拦下请求之后有没有清掉线程里的登录用户」。
 * 如果没清，线程被下一个请求复用时，那个请求会莫名其妙地带着上一个人的身份。
 */
class AuthInterceptorTest {

    /** 假装是一个需要 ADMIN 的接口 */
    static class FakeAdminController {
        @RequireRole("ADMIN")
        public void adminOnly() {
        }
    }

    /** 假装是一个需要登录的接口 */
    static class FakeUserController {
        @RequireLogin
        public void userOnly() {
        }
    }

    private final AuthInterceptor interceptor = new AuthInterceptor();

    /** 普通用户访问管理员接口：拦下，并且把线程里的用户清干净 */
    @Test
    void clearsContextWhenRejectedByRole() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.getSession(true).setAttribute(AuthInterceptor.SESSION_USER,
                new LoginUser(2L, "demo", "演示用户", "USER"));
        MockHttpServletResponse response = new MockHttpServletResponse();
        HandlerMethod handler = new HandlerMethod(new FakeAdminController(),
                FakeAdminController.class.getMethod("adminOnly"));

        boolean passed = interceptor.preHandle(request, response, handler);

        assertFalse(passed, "普通用户不该通过管理员接口");
        assertNull(AuthContext.get(), "拦下请求后必须清掉线程里的登录用户，否则线程复用会串号");
        assertTrue(response.getContentAsString().contains("3000"), "应返回 3000 无权限");
    }

    /** 没登录访问需要登录的接口：拦下，也要清干净 */
    @Test
    void clearsContextWhenNotLoggedIn() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();
        HandlerMethod handler = new HandlerMethod(new FakeUserController(),
                FakeUserController.class.getMethod("userOnly"));

        boolean passed = interceptor.preHandle(request, response, handler);

        assertFalse(passed, "没登录不该通过");
        assertNull(AuthContext.get());
        assertTrue(response.getContentAsString().contains("2000"), "应返回 2000 未登录");
    }

    /** 正常放行时，用户要留在线程里给后面的 Service 用 */
    @Test
    void keepsContextWhenAllowed() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.getSession(true).setAttribute(AuthInterceptor.SESSION_USER,
                new LoginUser(2L, "demo", "演示用户", "USER"));
        MockHttpServletResponse response = new MockHttpServletResponse();
        HandlerMethod handler = new HandlerMethod(new FakeUserController(),
                FakeUserController.class.getMethod("userOnly"));

        boolean passed = interceptor.preHandle(request, response, handler);

        assertTrue(passed);
        assertTrue(AuthContext.get() != null, "放行时 Service 要能拿到当前用户");
        assertTrue(AuthContext.get().getId() == 2L);
        // 请求结束的清理由 afterCompletion 负责，这里手动收尾，避免影响别的用例
        AuthContext.clear();
    }
}
