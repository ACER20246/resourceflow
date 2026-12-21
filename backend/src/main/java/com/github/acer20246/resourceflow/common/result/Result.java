package com.github.acer20246.resourceflow.common.result;


import com.github.acer20246.resourceflow.common.enums.ErrorCode;
import com.github.acer20246.resourceflow.common.filter.TraceIdFilter;

/**
 * 后端统一响应结果。
 *
 * <p>{@code code} 为业务码，成功固定为 {@code 200}；HTTP 状态由响应行表达。
 * 每次构造响应时都会读取当前请求 MDC 中的链路追踪 ID，便于关联日志。</p>
 *
 * @param code 业务响应码
 * @param message 面向调用方的提示信息
 * @param data 响应数据；失败响应或无数据成功响应时为 {@code null}
 * @param traceId 当前请求的链路追踪 ID；未经过链路过滤器时可能为 {@code null}
 * @param <T> 响应数据类型
 */
public record Result<T>(
        String code,
        String message,
        T data,
        String traceId

){
    /** 成功响应的业务码。 */
    public static final String SUCCESS_CODE = "200";

    /**
     * 构造不携带业务数据的成功响应。
     *
     * @param <T> 响应数据类型
     * @return 业务码为 {@code 200}、提示为 {@code success}、数据为 {@code null} 的响应
     */
    public static <T> Result<T> success() {
        return new Result<>(SUCCESS_CODE, "success", null, TraceIdFilter.getTraceId());
    }

    /**
     * 构造携带业务数据的成功响应。
     *
     * @param data 响应数据，可以为 {@code null}
     * @param <T> 响应数据类型
     * @return 业务码为 {@code 200}、提示为 {@code success} 的响应
     */
    public static <T> Result<T> success(T data) {
        return new Result<>(SUCCESS_CODE, "success", data, TraceIdFilter.getTraceId());
    }

    /**
     * 使用错误码及其默认提示文案构造失败响应。
     *
     * @param code 业务错误码
     * @param <T> 响应数据类型
     * @return 数据为 {@code null} 的失败响应
     */
    public static <T> Result<T> error(ErrorCode code) {
        return error(code, code.getMessage());
    }

    /**
     * 使用指定业务码并覆盖默认提示文案构造失败响应。
     *
     * @param code 业务错误码
     * @param message 自定义提示文案
     * @param <T> 响应数据类型
     * @return 数据为 {@code null} 的失败响应
     */
    public static <T> Result<T> error(ErrorCode code, String message) {
        return new Result<>(code.getCode(), message, null, TraceIdFilter.getTraceId());
    }
}
