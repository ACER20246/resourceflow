package com.github.acer20246.resourceflow.common.result;


import com.github.acer20246.resourceflow.common.enums.ErrorCode;
import com.github.acer20246.resourceflow.common.filter.TraceIdFilter;

/**
 * 后端统一返回结果。
 *
 * <p>{@code code} 只表示业务码，不重复表达 HTTP 状态码：
 * <ul>
 *   <li>成功固定为 {@link #SUCCESS_CODE}</li>
 *   <li>失败为 {@link ErrorCode#getCode()}，如 {@code COMMON_0001}、{@code WAITLIST_4002}</li>
 * </ul>
 * HTTP 状态码始终由响应状态行表达，不要写进 body。
 *
 * @param <T> 响应数据类型
 */
public record Result<T>(
        String code,
        String message,
        T data,
        String traceId

){
    /** 成功响应的业务码 */
    public static final String SUCCESS_CODE = "200";

    public static <T> Result<T> success() {
        return new Result<>(SUCCESS_CODE, "success", null, TraceIdFilter.getTraceId());
    }

    public static <T> Result<T> success(T data) {
        return new Result<>(SUCCESS_CODE, "success", data, TraceIdFilter.getTraceId());
    }

    public static <T> Result<T> error(ErrorCode code) {
        return error(code, code.getMessage());
    }

    /**
     * 使用业务码，但覆盖默认提示文案（如参数校验的具体字段错误）。
     *
     * @param code    业务错误码，提供 body 中的 code
     * @param message 返回给调用方的提示文案
     */
    public static <T> Result<T> error(ErrorCode code, String message) {
        return new Result<>(code.getCode(), message, null, TraceIdFilter.getTraceId());
    }
}
