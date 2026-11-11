package com.github.acer20246.resourceflow.common.exception;

import com.github.acer20246.resourceflow.common.enums.ErrorCode;
import com.github.acer20246.resourceflow.common.result.Result;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import lombok.extern.slf4j.Slf4j;

@RestControllerAdvice
@Slf4j
public class GlobalExceptionHandler{
    /**
     * 处理业务异常
     * @param e
     * @return
     */
    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<Result<Void>> handleBusinessException(BusinessException e){
        log.info("业务异常: code={}, message={}", e.getCode(), e.getMessage());
        // 业务码缺省时兜底为通用参数错误；提示文案优先保留异常里更具体的那条
        ErrorCode code = e.getCode() == null ? ErrorCode.BAD_REQUEST : e.getCode();
        String message = e.getMessage() == null ? code.getMessage() : e.getMessage();
        return ResponseEntity.status(code.getHttpStatus()).body(Result.error(code, message));
    }

    /**
     * 参数校验异常处理
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Result<Void>> HandleMethodArgumentNotValidException(MethodArgumentNotValidException e){
        String msg = e.getBindingResult()
                .getFieldErrors()
                .stream()
                .findFirst()
                .map(error->error.getDefaultMessage())
                .orElse("参数校验失败");
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Result.error(ErrorCode.BAD_REQUEST, msg));
    }

    /**
     * 请求json格式异常
     * @param e
     * @return
     */

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Result<Void>> handleHttpMessageNotReadableException(HttpMessageNotReadableException e){
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Result.error(ErrorCode.BAD_REQUEST, "请求参数异常"));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Result<Void>> handleUnexpectedException(Exception e) {
        log.error("未处理的服务端异常", e);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(Result.error(ErrorCode.INTERNAL_ERROR));
    }
}
