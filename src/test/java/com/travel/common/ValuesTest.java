package com.travel.common;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 这个测试盯的是一类很难查的 bug：接口收到了值，但判断成 false，
 * 而且照样返回 code=0。锁定 / 勾选 / 启用禁用三个功能都靠 truthy()。
 */
class ValuesTest {

    @Test
    @DisplayName("布尔值按原样判断")
    void booleanAsIs() {
        assertTrue(Values.truthy(Boolean.TRUE));
        assertFalse(Values.truthy(Boolean.FALSE));
    }

    @Test
    @DisplayName("数字 1 和 0 要认，这是脚本最容易传的形式")
    void numbersWork() {
        assertTrue(Values.truthy(1));
        assertTrue(Values.truthy(1L));
        assertFalse(Values.truthy(0));
    }

    @Test
    @DisplayName("字符串 true / 1 / yes 都算真，其他算假")
    void stringsWork() {
        assertTrue(Values.truthy("true"));
        assertTrue(Values.truthy("TRUE"));
        assertTrue(Values.truthy("1"));
        assertTrue(Values.truthy("yes"));
        assertTrue(Values.truthy(" yes "));
        assertFalse(Values.truthy("false"));
        assertFalse(Values.truthy("0"));
        assertFalse(Values.truthy("no"));
    }

    @Test
    @DisplayName("null 是假，不能抛异常")
    void nullIsFalse() {
        assertFalse(Values.truthy(null));
    }

    @Test
    @DisplayName("intOf 取不到就用默认值")
    void intOfFallsBack() {
        assertEquals(5, Values.intOf(null, 5));
        assertEquals(3, Values.intOf(3, 5));
        assertEquals(7, Values.intOf("7", 5));
        assertEquals(5, Values.intOf("abc", 5));
        assertEquals(5, Values.intOf("", 5));
    }
}
