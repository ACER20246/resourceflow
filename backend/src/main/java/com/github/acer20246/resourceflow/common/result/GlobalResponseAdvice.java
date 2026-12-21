package com.github.acer20246.resourceflow.common.result;

import org.springframework.core.io.Resource;
import jakarta.servlet.http.HttpServletRequest;
import org.jspecify.annotations.Nullable;
import org.springframework.core.MethodParameter;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseBodyAdvice;

/**
 * 全局响应包装：把 Controller 返回值自动包装为 {@link Result}，保证响应结构统一。
 *
 * <p>Swagger 文档、Actuator 端点、二进制资源、字符串等已有专用格式或消息转换器的返回值保持原样。</p>
 */
@ControllerAdvice
public class GlobalResponseAdvice implements ResponseBodyAdvice<Object> {
    private final HttpServletRequest request;

    /**
     * 创建全局响应包装器。
     *
     * @param request 当前 HTTP 请求，用于识别 Swagger 与 Actuator 等不包装路径
     */
    public GlobalResponseAdvice(HttpServletRequest request) {
        this.request = request;
    }

    /**
     * 判断本次控制器返回值是否需要统一包装。
     *
     * @param returnType 控制器方法返回类型信息
     * @param converterType 当前选中的 HTTP 消息转换器类型
     * @return 普通业务返回值返回 {@code true}；统一响应、ResponseEntity、二进制资源、
     *         字符串及 Swagger、Actuator 请求返回 {@code false}
     */
    @Override
    public boolean supports(MethodParameter returnType, Class<? extends HttpMessageConverter<?>> converterType) {
        String path = request.getRequestURI().substring(request.getContextPath().length());
        if (path.startsWith("/v3/api-docs") || path.startsWith("/actuator")) {
            return false;
        }

        Class<?> returnClass = returnType.getParameterType();
        //已经是统一响应，无需重复包装
        if(Result.class.isAssignableFrom(returnClass)) {
            return false;
        }
        //ResponseEntity不包装,ResponseEntity 通常用于自己控制 HTTP 状态码、响应头、响应体
        if(ResponseEntity.class.isAssignableFrom(returnClass)) {
            return false;
        }
        //二进制资源不封装，Resource是spring的资源类，包含文件流、字节流等
        if(Resource.class.isAssignableFrom(returnClass)) {
            return false;
        }
        if (byte[].class.isAssignableFrom(returnClass)) {
            return false;
        }
        // String 使用 StringHttpMessageConverter,不能直接包装成 Result
        if (String.class.isAssignableFrom(returnClass)) {
            return false;
        }
        return true;
    }

    /**
     * 将普通业务响应体包装为统一成功响应。
     *
     * @param body 原始响应体，可以为 {@code null}
     * @param returnType 控制器方法返回类型信息
     * @param selectedContentType 当前响应的媒体类型
     * @param selectedConverterType 当前选中的 HTTP 消息转换器类型
     * @param request 当前 HTTP 请求
     * @param response 当前 HTTP 响应
     * @return 包装后的 {@link Result}；Swagger 文档请求返回原始响应体
     */
    @Override
    public @Nullable Object beforeBodyWrite(@Nullable Object body, MethodParameter returnType, MediaType selectedContentType, Class<? extends HttpMessageConverter<?>> selectedConverterType, ServerHttpRequest request, ServerHttpResponse response) {
        // SpringDoc 接口必须返回原始文档，包装后 Swagger UI 会回退到默认的 Petstore 地址
        String path = request.getURI().getPath();
        if ("/v3/api-docs".equals(path) || path.startsWith("/v3/api-docs/")) {
            return body;
        }
        return Result.success(body);
    }
}
