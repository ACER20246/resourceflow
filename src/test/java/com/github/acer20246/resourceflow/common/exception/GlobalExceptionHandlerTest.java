package com.github.acer20246.resourceflow.common.exception;

import com.github.acer20246.resourceflow.common.enums.ErrorCode;
import com.github.acer20246.resourceflow.common.enums.Status;
import com.github.acer20246.resourceflow.common.result.Result;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.mock.http.MockHttpInputMessage;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.lang.reflect.Method;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * {@link GlobalExceptionHandler} 单元测试：验证各类异常到统一响应结构的映射。
 */
@ActiveProfiles({"dev","test"})
class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    /**
     * 仅用于构造 MethodParameter 的占位方法。
     */
    @SuppressWarnings("unused")
    private void placeholder() {
    }

    private MethodParameter buildMethodParameter() {
        Method method;
        try {
            method = GlobalExceptionHandlerTest.class.getDeclaredMethod("placeholder");
        } catch (NoSuchMethodException e) {
            throw new IllegalStateException(e);
        }
        return new MethodParameter(method, -1);
    }

    @Test
    @DisplayName("业务异常无 code 时兜底为 COMMON_0001，并保留原始消息")
    void handleBusinessExceptionWithoutCode() {
        // act
        ResponseEntity<Result<Void>> responseEntity = handler.handleBusinessException(
                new BusinessException("预约时间段已被占用", null));
        Result<Void> result = responseEntity.getBody();

        // assert
        assertThat(responseEntity.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(result.code()).isEqualTo(ErrorCode.BAD_REQUEST.getCode());
        assertThat(result.message()).isEqualTo("预约时间段已被占用");
        assertThat(result.data()).isNull();
    }

    @Test
    @DisplayName("业务异常带 ErrorCode 时透出业务码与对应 HTTP 状态")
    void handleBusinessExceptionWithCode() {
        // act
        ResponseEntity<Result<Void>> responseEntity = handler.handleBusinessException(
                new BusinessException(ErrorCode.WAITLIST_STATUS_INVALID));
        Result<Void> result = responseEntity.getBody();

        // assert
        assertThat(responseEntity.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(result.code()).isEqualTo("WAITLIST_4004");
        assertThat(result.message()).isEqualTo(ErrorCode.WAITLIST_STATUS_INVALID.getMessage());
    }

    @Test
    @DisplayName("参数校验异常取第一条字段错误消息")
    void handleMethodArgumentNotValidException() {
        // arrange
        BeanPropertyBindingResult bindingResult =
                new BeanPropertyBindingResult(new Object(), "target");
        bindingResult.addError(new FieldError("target", "username", "用户名不能为空"));

        // act
        ResponseEntity<Result<Void>> responseEntity = handler.HandleMethodArgumentNotValidException(
                new MethodArgumentNotValidException(buildMethodParameter(), bindingResult));
        Result<Void> result = responseEntity.getBody();

        // assert
        assertThat(result.code()).isEqualTo(ErrorCode.BAD_REQUEST.getCode());
        assertThat(result.message()).isEqualTo("用户名不能为空");
        assertThat(result.data()).isNull();
    }

    @Test
    @DisplayName("参数校验异常无字段错误时返回“参数校验失败”")
    void handleMethodArgumentNotValidExceptionWithoutFieldErrors() {
        // arrange
        BeanPropertyBindingResult bindingResult =
                new BeanPropertyBindingResult(new Object(), "target");

        // act
        ResponseEntity<Result<Void>> responseEntity = handler.HandleMethodArgumentNotValidException(
                new MethodArgumentNotValidException(buildMethodParameter(), bindingResult));
        Result<Void> result = responseEntity.getBody();

        // assert
        assertThat(result.code()).isEqualTo(ErrorCode.BAD_REQUEST.getCode());
        assertThat(result.message()).isEqualTo("参数校验失败");
    }

    @Test
    @DisplayName("请求体不可读异常映射为“请求参数异常”")
    void handleHttpMessageNotReadableException() {
        // act
        ResponseEntity<Result<Void>> responseEntity = handler.handleHttpMessageNotReadableException(
                new HttpMessageNotReadableException("bad json", new MockHttpInputMessage(new byte[0])));
        Result<Void> result = responseEntity.getBody();
        // assert
        assertThat(result.code()).isEqualTo(ErrorCode.BAD_REQUEST.getCode());
        assertThat(result.message()).isEqualTo("请求参数异常");
        assertThat(result.data()).isNull();
    }

    @Test
    @DisplayName("枚举参数不合法时映射为 400 并提示允许值")
    void handleEnumTypeMismatchException() {
        MethodArgumentTypeMismatchException ex = new MethodArgumentTypeMismatchException(
                "1", Status.class, "status", buildMethodParameter(), new IllegalArgumentException("bad enum"));

        ResponseEntity<Result<Void>> responseEntity = handler.handleMethodArgumentTypeMismatchException(ex);
        Result<Void> result = responseEntity.getBody();

        assertThat(responseEntity.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(result.code()).isEqualTo(ErrorCode.BAD_REQUEST.getCode());
        assertThat(result.message()).contains("status").contains("ENABLED").contains("DISABLED");
    }

    @Test
    @DisplayName("未知异常映射为 code COMMON_0009“服务器内部错误”")
    void handleUnexpectedException() {
        // act
        ResponseEntity<Result<Void>> responseEntity = handler.handleUnexpectedException(
                new RuntimeException("unexpected error"));
        Result<Void> result = responseEntity.getBody();

        // assert
        assertThat(responseEntity.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(result.code()).isEqualTo(ErrorCode.INTERNAL_ERROR.getCode());
        assertThat(result.message()).isEqualTo("服务器内部错误");
        assertThat(result.data()).isNull();
    }
}