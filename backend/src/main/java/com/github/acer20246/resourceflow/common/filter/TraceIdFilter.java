package com.github.acer20246.resourceflow.common.filter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.MDC;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.UUID;

/**
 * 链路追踪过滤器：为每个请求生成或沿用 TraceId，写入 MDC 与响应头，便于日志关联。
 */
public class TraceIdFilter extends OncePerRequestFilter {
    private static final String TRACE_ID="traceId";
    private static final String TRACE_ID_HEADER = "X-TraceId";

    /**
     * 获取当前线程 MDC 中的链路追踪 ID。
     *
     * @return 当前请求的 TraceId；未设置或请求处理已结束时返回 {@code null}
     */
    public static String getTraceId(){
        return MDC.get(TRACE_ID);
    }
    /**
     * 为当前请求生成或沿用 TraceId，并写入日志 MDC 与响应头。
     *
     * <p>优先使用请求头 {@code X-TraceId}；未携带时生成 32 位 UUID 字符串。
     * 请求完成后始终清理 MDC，避免线程复用导致链路 ID 串用。</p>
     *
     * @param request 当前 HTTP 请求
     * @param response 当前 HTTP 响应
     * @param filterChain 后续过滤器链
     * @throws ServletException 当后续过滤器处理发生 Servlet 异常时抛出
     * @throws IOException 当后续过滤器处理发生 I/O 异常时抛出
     */
    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain) throws ServletException, IOException {
        String traceId = request.getHeader(TRACE_ID_HEADER);
        if(traceId == null||traceId.isEmpty()){
            traceId = UUID.randomUUID().toString().replace("-","");
        }
        try {
            MDC.put(TRACE_ID,traceId);
            response.setHeader(TRACE_ID_HEADER,traceId);
            filterChain.doFilter(request,response);
        }finally {
            MDC.remove(TRACE_ID);
        }

    }
}
