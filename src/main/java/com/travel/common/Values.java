package com.travel.common;

/**
 * 一个很小的工具：把请求体里的「是/否」判断清楚。
 *
 * <p>为什么需要它：接口收的是 {@code Map<String,Object>}，前端一般传 {@code true/false}，
 * 但用脚本、Postman 或者别的客户端时可能传 {@code 1}、{@code "true"}、{@code "1"}。
 * 如果只写 {@code Boolean.TRUE.equals(body.get("x"))}，传 1 会被悄悄当成 false，
 * 这种「不报错但做反了」的 bug 最难查。</p>
 */
public final class Values {

    private Values() {
    }

    /** 传进来什么，判断它是不是「真」 */
    public static boolean truthy(Object v) {
        if (v == null) {
            return false;
        }
        if (v instanceof Boolean) {
            return (Boolean) v;
        }
        if (v instanceof Number) {
            return ((Number) v).doubleValue() != 0;
        }
        String s = String.valueOf(v).trim();
        return "1".equals(s) || "true".equalsIgnoreCase(s) || "yes".equalsIgnoreCase(s);
    }

    /** 取一个整数，取不到就用默认值 */
    public static int intOf(Object v, int def) {
        if (v == null) {
            return def;
        }
        if (v instanceof Number) {
            return ((Number) v).intValue();
        }
        try {
            return Integer.parseInt(String.valueOf(v).trim());
        } catch (NumberFormatException e) {
            return def;
        }
    }
}
