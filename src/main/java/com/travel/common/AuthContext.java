package com.travel.common;

/**
 * 保存「当前请求是谁在访问」。
 * 拦截器在请求进来时 set，请求结束时 clear，Service 里随时用 AuthContext.get() 取。
 * 用 ThreadLocal 是因为每个请求由一个线程处理，互不干扰。
 */
public class AuthContext {

    private static final ThreadLocal<LoginUser> HOLDER = new ThreadLocal<>();

    public static void set(LoginUser user) {
        HOLDER.set(user);
    }

    /** 取当前登录用户，没登录返回 null */
    public static LoginUser get() {
        return HOLDER.get();
    }

    /** 取当前登录用户，没登录直接抛「未登录」异常 */
    public static LoginUser require() {
        LoginUser user = HOLDER.get();
        if (user == null) {
            throw new BizException(2000, "请先登录");
        }
        return user;
    }

    /** 取当前登录用户ID */
    public static Long userId() {
        return require().getId();
    }

    public static void clear() {
        HOLDER.remove();
    }
}
