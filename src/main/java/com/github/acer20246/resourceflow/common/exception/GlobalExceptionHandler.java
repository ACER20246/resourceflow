package com.github.acer20246.resourceflow.common.exception;

import com.github.acer20246.resourceflow.common.enums.ErrorCode;
import com.github.acer20246.resourceflow.common.result.Result;
import jakarta.validation.ConstraintViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.BindException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import lombok.extern.slf4j.Slf4j;

import java.util.Arrays;
import java.util.stream.Collectors;

/**
 * 全局异常处理器：把业务异常、参数校验失败及未预期异常转换为统一的 {@link Result} 响应。
 */
@RestControllerAdvice
@Slf4j
public class GlobalExceptionHandler{
    /**
     * 处理业务异常，使用异常携带的错误码与提示文案构造响应。
     *
     * @param e 业务异常
     * @return 对应 HTTP 状态的统一错误响应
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
     * 处理请求体参数校验失败，返回首个字段错误提示。
     *
     * @param e 参数校验异常
     * @return 400 错误响应
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Result<Void>> HandleMethodArgumentNotValidException(MethodArgumentNotValidException e){
        String msg = e.getBindingResult()
                .getAllErrors()
                .stream()
                .findFirst()
                .map(error -> error.getDefaultMessage())
                .orElse("参数校验失败");
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Result.error(ErrorCode.BAD_REQUEST, msg));
    }

    /**
     * 处理方法参数或路径变量上的约束校验失败。
     *
     * @param e 约束校验异常
     * @return 400 错误响应
     */
    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<Result<Void>> handleConstraintViolationException(ConstraintViolationException e) {
        String msg = e.getConstraintViolations()
                .stream()
                .findFirst()
                .map(violation -> violation.getMessage())
                .orElse("参数校验失败");
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Result.error(ErrorCode.BAD_REQUEST, msg));
    }

    /**
     * 处理请求体无法解析（如 JSON 格式错误）的情况。
     *
     * @param e 请求体读取异常
     * @return 400 错误响应
     */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Result<Void>> handleHttpMessageNotReadableException(HttpMessageNotReadableException e){
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Result.error(ErrorCode.BAD_REQUEST, "请求参数异常"));
    }

    /**
     * 处理参数类型不匹配，枚举参数会列出全部允许值。
     *
     * @param e 参数类型不匹配异常
     * @return 400 错误响应
     */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<Result<Void>> handleMethodArgumentTypeMismatchException(MethodArgumentTypeMismatchException e) {
        Class<?> requiredType = e.getRequiredType();
        if (requiredType != null && requiredType.isEnum()) {
            String allowed = Arrays.stream(requiredType.getEnumConstants())
                    .map(Object::toString)
                    .collect(Collectors.joining(" / "));
            String msg = "参数 %s 值不合法，允许值: %s".formatted(e.getName(), allowed);
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Result.error(ErrorCode.BAD_REQUEST, msg));
        }
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(Result.error(ErrorCode.BAD_REQUEST, "参数类型不合法: " + e.getName()));
    }

    /**
     * 处理缺少必要请求参数的情况。
     *
     * @param e 缺少参数异常
     * @return 400 错误响应
     */
    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<Result<Void>> handleMissingServletRequestParameterException(MissingServletRequestParameterException e) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(Result.error(ErrorCode.BAD_REQUEST, "缺少必要参数: " + e.getParameterName()));
    }

    /**
     * 处理表单或查询参数绑定失败。
     *
     * @param e 参数绑定异常
     * @return 400 错误响应
     */
    @ExceptionHandler(BindException.class)
    public ResponseEntity<Result<Void>> handleBindException(BindException e) {
        String msg = e.getBindingResult()
                .getAllErrors()
                .stream()
                .findFirst()
                .map(error -> error.getDefaultMessage())
                .orElse("请求参数绑定失败");
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Result.error(ErrorCode.BAD_REQUEST, msg));
    }

    /**
     * 兜底处理未预期异常，记录错误日志并返回 500 响应，避免泄露内部细节。
     *
     * @param e 未处理的异常
     * @return 500 错误响应
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<Result<Void>> handleUnexpectedException(Exception e) {
        log.error("未处理的服务端异常", e);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(Result.error(ErrorCode.INTERNAL_ERROR));
    }
}
