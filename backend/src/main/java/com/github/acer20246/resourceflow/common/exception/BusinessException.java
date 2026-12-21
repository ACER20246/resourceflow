package com.github.acer20246.resourceflow.common.exception;

import com.github.acer20246.resourceflow.common.enums.ErrorCode;
import lombok.Getter;

import java.io.Serial;

/**
 * 业务异常，携带 {@link ErrorCode} 以便全局异常处理器生成对应业务码和 HTTP 状态。
 */
public class BusinessException extends RuntimeException {
    @Serial
    private static final long serialVersionUID = 1L;
    /** 业务错误码，可能为 {@code null}。 */
    @Getter
    private final ErrorCode code;

    /**
     * 创建携带自定义提示与业务错误码的异常。
     *
     * @param message 异常提示信息
     * @param code 业务错误码；为 {@code null} 时由全局处理器按通用参数错误兜底
     */
    public BusinessException(String message, ErrorCode code) {
        super(message);
        this.code = code;
    }
    /**
     * 创建携带自定义提示、业务错误码和原始原因的异常。
     *
     * @param message 异常提示信息
     * @param code 业务错误码
     * @param cause 导致当前业务异常的原始异常
     */
    public BusinessException(String message, ErrorCode code, Throwable cause) {
        super(message, cause);
        this.code = code;
    }
    /**
     * 使用业务错误码及其默认提示创建异常。
     *
     * @param code 业务错误码，默认提示取自 {@link ErrorCode#getMessage()}
     */
    public BusinessException(ErrorCode code) {
        super(code.getMessage());
        this.code = code;
    }
    /**
     * 创建仅携带自定义提示信息的业务异常。
     *
     * @param message 异常提示信息；业务错误码为 {@code null}，由全局处理器兜底映射
     */
    public BusinessException(String message) {
        super(message);
        this.code = null;
    }
}
