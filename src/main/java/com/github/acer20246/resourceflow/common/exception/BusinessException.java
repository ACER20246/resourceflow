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

    public BusinessException(String message, ErrorCode code) {
        super(message);
        this.code = code;
    }
    public BusinessException(String message, ErrorCode code, Throwable cause) {
        super(message, cause);
        this.code = code;
    }
    public BusinessException(ErrorCode code) {
        super(code.getMessage());
        this.code = code;
    }
    public BusinessException(String message) {
        super(message);
        this.code = null;
    }
}
