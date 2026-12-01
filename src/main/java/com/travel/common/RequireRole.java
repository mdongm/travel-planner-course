package com.travel.common;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 标在 Controller 方法（或整个类）上，表示「只有指定角色能访问」。
 * 例：@RequireRole("ADMIN") 表示只有平台管理员能进。
 */
@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
public @interface RequireRole {

    /** 允许访问的角色，任意一个匹配即可 */
    String[] value();
}
