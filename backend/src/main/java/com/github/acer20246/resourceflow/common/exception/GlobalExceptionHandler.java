package com.github.acer20246.resourceflow.common.exception;

import com.github.acer20246.resourceflow.common.enums.ErrorCode;
import com.github.acer20246.resourceflow.common.result.Result;
import jakarta.validation.ConstraintViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.BindException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.util.Arrays;
import java.util.stream.Collectors;

/**
 * 全局异常处理器：把业务异常、参数校验失败及未预期异常转换为统一的 {@link Result} 响应。
 */
@RestControllerAdvice
@Slf4j
public class GlobalExceptionHandler{
    /**
     * 处理业务异常，并按业务错误码映射 HTTP 状态和统一响应体。
     *
     * @param e 业务异常
     * @return 包含业务码与提示信息的响应；错误码缺失时按通用参数错误处理，
     *         异常提示为空时使用错误码默认文案
     */
    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<Result<Void>> handleBusinessException(BusinessException e){
        log.warn("业务异常: code={}, message={}", e.getCode(), e.getMessage());
        // 业务码缺省时兜底为通用参数错误；提示文案优先保留异常里更具体的那条
        ErrorCode code = e.getCode() == null ? ErrorCode.BAD_REQUEST : e.getCode();
        String message = e.getMessage() == null ? code.getMessage() : e.getMessage();
        return ResponseEntity.status(code.getHttpStatus()).body(Result.error(code, message));
    }

    /**
     * 处理请求体对象的 Bean Validation 校验失败。
     *
     * @param e 请求体参数校验异常
     * @return HTTP 400 响应，提示取首个字段错误；没有错误详情时使用通用提示
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Result<Void>> handleMethodArgumentNotValidException(MethodArgumentNotValidException e){
        String msg = e.getBindingResult()
                .getAllErrors()
                .stream()
                .findFirst()
                .map(error -> error.getDefaultMessage())
                .orElse("参数校验失败");
        log.warn("请求体参数校验失败: {}", msg);
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Result.error(ErrorCode.BAD_REQUEST, msg));
    }

    /**
     * 处理方法参数、路径变量或请求参数上的约束校验失败。
     *
     * @param e 约束校验异常
     * @return HTTP 400 响应，提示取首个约束错误；没有错误详情时使用通用提示
     */
    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<Result<Void>> handleConstraintViolationException(ConstraintViolationException e) {
        String msg = e.getConstraintViolations()
                .stream()
                .findFirst()
                .map(violation -> violation.getMessage())
                .orElse("参数校验失败");
        log.warn("请求参数约束校验失败: {}", msg);
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Result.error(ErrorCode.BAD_REQUEST, msg));
    }

    /**
     * 处理请求体无法读取或反序列化失败，例如 JSON 格式错误。
     *
     * @param e HTTP 消息不可读异常
     * @return HTTP 400 响应，使用不泄露内部解析细节的通用参数错误提示
     */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Result<Void>> handleHttpMessageNotReadableException(HttpMessageNotReadableException e){
        log.warn("请求体无法读取或反序列化失败: {}", e.getMessage());
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Result.error(ErrorCode.BAD_REQUEST, "请求参数异常"));
    }

    /**
     * 处理请求参数无法转换为目标类型的问题。
     *
     * @param e 方法参数类型转换异常
     * @return HTTP 400 响应；目标类型为枚举时列出全部允许值，其他类型返回参数名与类型错误提示
     */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<Result<Void>> handleMethodArgumentTypeMismatchException(MethodArgumentTypeMismatchException e) {
        log.warn("请求参数类型不匹配: name={}, requiredType={}, message={}", e.getName(), e.getRequiredType(), e.getMessage());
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
     * 处理请求缺少必需参数的问题。
     *
     * @param e 缺少请求参数异常
     * @return HTTP 400 响应，提示中包含缺失参数的名称
     */
    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<Result<Void>> handleMissingServletRequestParameterException(MissingServletRequestParameterException e) {
        log.warn("请求缺少必要参数: {}", e.getParameterName());
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(Result.error(ErrorCode.BAD_REQUEST, "缺少必要参数: " + e.getParameterName()));
    }

    /**
     * 处理表单或查询参数绑定与校验失败。
     *
     * @param e 参数绑定异常
     * @return HTTP 400 响应，提示取首个绑定错误；没有错误详情时使用通用提示
     */
    @ExceptionHandler(BindException.class)
    public ResponseEntity<Result<Void>> handleBindException(BindException e) {
        String msg = e.getBindingResult()
                .getAllErrors()
                .stream()
                .findFirst()
                .map(error -> error.getDefaultMessage())
                .orElse("请求参数绑定失败");
        log.warn("请求参数绑定失败: {}", msg);
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Result.error(ErrorCode.BAD_REQUEST, msg));
    }

    /**
     * 兜底处理未预期异常。
     *
     * <p>记录完整错误日志，但只向客户端返回通用内部错误提示，避免泄露实现细节。</p>
     *
     * @param e 未被其他处理器匹配的异常
     * @return HTTP 500 统一错误响应
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<Result<Void>> handleUnexpectedException(Exception e) {
        log.error("未处理的服务端异常", e);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(Result.error(ErrorCode.INTERNAL_ERROR));
    }

    /**
     * 处理请求的资源不存在问题。
     *
     * @param e 资源未找到异常
     * @return HTTP 404 响应，提示资源不存在
     */
    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<Result<Void>> handleNoResourceFoundException(NoResourceFoundException e) {
        log.warn("请求的资源不存在: path={}", e.getResourcePath());
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Result.error(ErrorCode.NOT_FOUND));
    }

    /**
     * 处理请求方法不支持问题。
     *
     * @param e 请求方法不支持异常
     * @return HTTP 405 响应，提示请求方法不支持
     */
    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<Result<Void>> handleHttpRequestMethodNotSupportedException(HttpRequestMethodNotSupportedException e) {
        log.warn("请求方法不支持: method={}", e.getMethod());
        return ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED).body(Result.error(ErrorCode.BAD_REQUEST, "请求方法不支持"));
    }
}
