package com.travel.common;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * XSS 工具的单元测试。
 * 这几个方法被留言、景点简介、后台配置等地方共用，属于安全底线，必须盯住。
 */
class XssUtilTest {

    @Test
    void hasScriptCatchScriptTag() {
        assertTrue(XssUtil.hasScript("<script>alert(1)</script>"));
        assertTrue(XssUtil.hasScript("<SCRIPT>alert('x')</SCRIPT>"));
        assertTrue(XssUtil.hasScript("   <script src=x></script>   "));
    }

    @Test
    void hasScriptCatchEventAndProtocol() {
        assertTrue(XssUtil.hasScript("<img src=x onerror=alert(1)>"));
        assertTrue(XssUtil.hasScript("<body onload=alert(1)>"));
        assertTrue(XssUtil.hasScript("javascript:alert(1)"));
        assertTrue(XssUtil.hasScript("<iframe src=//evil></iframe>"));
    }

    @Test
    void hasScriptPassNormalText() {
        assertFalse(XssUtil.hasScript("明天去宽窄巷子，晚上吃火锅"));
        assertFalse(XssUtil.hasScript("这家店的招牌是麻婆豆腐，人均 70"));
        assertFalse(XssUtil.hasScript(null));
        assertFalse(XssUtil.hasScript(""));
    }

    @Test
    void escapeNeutralisesAngleBrackets() {
        String out = XssUtil.escape("<script>alert(1)</script>");
        assertFalse(out.contains("<"));
        assertFalse(out.contains(">"));
        assertTrue(out.contains("&lt;"));
        assertTrue(out.contains("&gt;"));
    }

    @Test
    void escapeKeepsPlainText() {
        assertEquals("成都三日游", XssUtil.escape("成都三日游"));
        assertNull(XssUtil.escape(null));
    }

    @Test
    void maskPhoneHidesMiddle() {
        String masked = XssUtil.maskPhone("13800138000");
        assertTrue(masked.contains("****"), "中间四位应该被打码，实际：" + masked);
        assertFalse(masked.contains("0013"), "不能把中间四位露出来");
    }
}
