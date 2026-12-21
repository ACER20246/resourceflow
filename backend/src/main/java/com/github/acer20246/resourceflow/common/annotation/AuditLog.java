package com.github.acer20246.resourceflow.common.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface AuditLog {
    /** 业务模块名称 */
    String module() default "";
    /** 业务操作名称 */
    String operation() default "";
    /** 操作对象*/
    String targetType() default "";
    /** 目标对象 ID 的 SpEL 表达式，支持入参（如 #userId）与返回值（如 #result?.reservationId） */
    String targetId() default "";
}
