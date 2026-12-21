package com.github.acer20246.resourceflow.common.aspect;

import com.github.acer20246.resourceflow.common.annotation.AuditLog;
import com.github.acer20246.resourceflow.common.filter.TraceIdFilter;
import com.github.acer20246.resourceflow.entity.OperationLog;
import com.github.acer20246.resourceflow.service.OperationLogService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.core.DefaultParameterNameDiscoverer;
import org.springframework.core.ParameterNameDiscoverer;
import org.springframework.expression.ExpressionParser;
import org.springframework.expression.spel.standard.SpelExpressionParser;
import org.springframework.expression.spel.support.SimpleEvaluationContext;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;

@Slf4j
@Aspect
@Component
@RequiredArgsConstructor
public class AuditLogAspect {

    private static final ExpressionParser SPEL = new SpelExpressionParser();
    private static final ParameterNameDiscoverer NAME_DISCOVERER = new DefaultParameterNameDiscoverer();
    /** 最大 IP 地址长度，IPv6 地址最长为 45 个字符。 */
    private static final int MAX_IP_ADDRESS_LENGTH = 45;
    /** 最大 User-Agent 长度，避免数据库字段溢出。 */
    private static final int MAX_USER_AGENT_LENGTH = 512;
    /** 最大目标 ID 长度，避免数据库字段溢出。 */
    private static final int MAX_TARGET_ID_LENGTH = 64;

    private final OperationLogService operationLogService;
    private final ObjectMapper objectMapper;

    @Around("@annotation(auditLog)")
    public Object around(ProceedingJoinPoint point, AuditLog auditLog) throws Throwable {
        OperationLog opLog = new OperationLog();
        opLog.setModule(auditLog.module());
        opLog.setAction(auditLog.operation());
        opLog.setTargetType(auditLog.targetType() == null || auditLog.targetType().isBlank() ? null : auditLog.targetType());
        opLog.setResult("SUCCESS");
        opLog.setCreatedAt(LocalDateTime.now());

        try {
            opLog.setTraceId(TraceIdFilter.getTraceId());
            if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attrs) {
                HttpServletRequest req = attrs.getRequest();
                opLog.setIpAddress(truncate(req.getRemoteAddr(), MAX_IP_ADDRESS_LENGTH));
                opLog.setUserAgent(truncate(req.getHeader("User-Agent"), MAX_USER_AGENT_LENGTH));
            }
            Authentication auth = SecurityContextHolder.getContext().getAuthentication();
            if (auth != null && auth.isAuthenticated() && !(auth instanceof AnonymousAuthenticationToken)    && auth.getPrincipal() instanceof Long userId) {
                opLog.setOperatorUserId(userId);
            }
        } catch (Exception e) {
            log.debug("采集审计信息失败: {}", e.getMessage());
        }
        opLog.setDetailJson(buildDetail(point.getArgs(), null));
        Object result = null;
        try {
            result = point.proceed();
            return result;
        } catch (Throwable ex) {
            opLog.setResult("FAILURE");
            String error = ex.getMessage() != null ? ex.getMessage() : ex.getClass().getSimpleName();
            opLog.setDetailJson(buildDetail(point.getArgs(), error));
            throw ex;
        } finally {
            try {
                opLog.setTargetId(truncate(resolveTargetId(point, auditLog.targetId(), result), MAX_TARGET_ID_LENGTH));
                operationLogService.record(opLog);
            } catch (Exception e) {
                log.warn("投递审计日志失败: {}", e.getMessage());
            }
        }
    }
    private String buildDetail(Object[] args, String error) {
        Map<String, Object> detail = new LinkedHashMap<>();
        if (args != null) {
            detail.put("args", Arrays.stream(args)
                    .filter(a -> !(a instanceof HttpServletRequest))
                    .toArray());
        }
        if (error != null) detail.put("error", error);
        try {
            return objectMapper.writeValueAsString(detail);
        } catch (Exception e) {
            return "{}";
        }
    }
    private String resolveTargetId(ProceedingJoinPoint point, String spel, Object result) {
        if (spel == null || spel.isBlank()) return null;
        try {
            String[] names = NAME_DISCOVERER.getParameterNames(((MethodSignature) point.getSignature()).getMethod());
            Object[] args = point.getArgs();
            SimpleEvaluationContext ctx = SimpleEvaluationContext.forReadOnlyDataBinding().build();
            for (int i = 0; i < args.length; i++) {
                ctx.setVariable("p" + i, args[i]);
                if (names != null && i < names.length) ctx.setVariable(names[i], args[i]);
            }
            ctx.setVariable("result", result);
            Object value = SPEL.parseExpression(spel).getValue(ctx);
            return value == null ? null : String.valueOf(value);
        } catch (Exception e) {
            log.debug("解析 targetId 失败: expr={}, err={}", spel, e.getMessage());
            return null;
        }
    }

    /**
     * 截断字符串到指定长度，避免数据库字段溢出。
     */
    private static String truncate(String value, int maxLength) {
        if (value == null || value.length() <= maxLength) {
            return value;
        }
        return value.substring(0, maxLength);
    }
}