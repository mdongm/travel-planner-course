package com.travel.common;

/**
 * 防 XSS 小工具。
 *
 * XSS（跨站脚本）就是：用户在留言里写了 &lt;script&gt;alert(1)&lt;/script&gt;，
 * 页面直接用 innerHTML 显示，这段脚本就在别人的浏览器里执行了。
 * 防两层：① 存库前把尖括号等符号转义；② 前端用 textContent 显示，不拼 innerHTML。
 */
public class XssUtil {

    /** 把 HTML 特殊字符换成实体，存库前调用 */
    public static String escape(String input) {
        if (input == null) {
            return null;
        }
        StringBuilder sb = new StringBuilder(input.length() + 16);
        for (int i = 0; i < input.length(); i++) {
            char c = input.charAt(i);
            switch (c) {
                case '<' -> sb.append("&lt;");
                case '>' -> sb.append("&gt;");
                case '"' -> sb.append("&quot;");
                case '\'' -> sb.append("&#39;");
                case '&' -> sb.append("&amp;");
                default -> sb.append(c);
            }
        }
        return sb.toString();
    }

    /**
     * 只检查「会变成代码」的那几类输入，用来在提交留言时直接拦掉。
     * 骂人的话不在这里拦——那种交给管理后台审核，不能因为一个人说话冲就不让他留言。
     */
    public static boolean hasScript(String text) {
        if (text == null || text.isBlank()) {
            return false;
        }
        String lower = text.toLowerCase();
        String[] risks = {"<script", "javascript:", "onerror=", "onload=", "<iframe", "alert("};
        for (String risk : risks) {
            if (lower.contains(risk)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 检查一段文本里有没有明显危险的内容（给管理后台的「不当内容审核」用）。
     * 返回命中的原因，没命中返回 null。
     */
    public static String detectRisk(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        String lower = text.toLowerCase();
        String[] risks = {"<script", "javascript:", "onerror=", "onload=", "<iframe", "alert("};
        for (String risk : risks) {
            if (lower.contains(risk)) {
                return "包含可疑脚本：" + risk;
            }
        }
        String[] badWords = {"垃圾", "骗子", "傻", "滚"};
        for (String word : badWords) {
            if (text.contains(word)) {
                return "包含不当用语：" + word;
            }
        }
        return null;
    }

    /** 敏感信息打码，日志里别把手机号整条打出来 */
    public static String maskPhone(String phone) {
        if (phone == null || phone.length() < 7) {
            return phone;
        }
        return phone.substring(0, 3) + "****" + phone.substring(phone.length() - 4);
    }
}
