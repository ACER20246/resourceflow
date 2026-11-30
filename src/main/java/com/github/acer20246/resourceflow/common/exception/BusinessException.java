package com.github.acer20246.resourceflow.common.exception;

import com.github.acer20246.resourceflow.common.enums.ErrorCode;
import lombok.Getter;

import java.io.Serial;

public class BusinessException extends RuntimeException {
    @Serial
    private static final long serialVersionUID = 1L;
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
