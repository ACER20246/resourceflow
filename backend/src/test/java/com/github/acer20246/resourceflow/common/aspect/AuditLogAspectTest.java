package com.github.acer20246.resourceflow.common.aspect;

import com.github.acer20246.resourceflow.common.annotation.AuditLog;
import com.github.acer20246.resourceflow.common.enums.ErrorCode;
import com.github.acer20246.resourceflow.common.exception.BusinessException;
import com.github.acer20246.resourceflow.entity.OperationLog;
import com.github.acer20246.resourceflow.service.OperationLogService;
import com.github.acer20246.resourceflow.vo.ReservationVO;
import jakarta.servlet.http.HttpServletRequest;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.reflect.MethodSignature;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.lang.reflect.Method;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** {@link AuditLogAspect} 单元测试：覆盖成功/失败留痕、SpEL 提取入参和返回值、上下文采集与异常隔离。 */
@ExtendWith(MockitoExtension.class)
class AuditLogAspectTest {

    @Mock
    private OperationLogService operationLogService;

    private AuditLogAspect aspect;

    @BeforeEach
    void setUp() {
        ObjectMapper objectMapper = JsonMapper.builder().build();
        aspect = new AuditLogAspect(operationLogService, objectMapper);
    }

    @AfterEach
    void tearDown() {
        MDC.clear();
        RequestContextHolder.resetRequestAttributes();
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("成功执行：采集 traceId、IP、UA、操作人，并用 SpEL 从入参提取 targetId 且排除 HttpServletRequest")
    void aroundRecordsSuccessWithParamSpelAndRequestContext() throws Throwable {
        MDC.put("traceId", "trace-audit-001");
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("10.0.0.8");
        request.addHeader("User-Agent", "JUnit-Test-Agent");
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(1L, null, List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))));

        Method method = SampleTarget.class.getDeclaredMethod("updateUserRole", Long.class, String.class, HttpServletRequest.class);
        AuditLog auditLog = method.getAnnotation(AuditLog.class);
        ProceedingJoinPoint point = mockJoinPoint(method, new Object[]{42L, "ADMIN", request});
        when(point.proceed()).thenReturn(true);

        Object ret = aspect.around(point, auditLog);

        assertThat(ret).isEqualTo(true);
        ArgumentCaptor<OperationLog> captor = ArgumentCaptor.forClass(OperationLog.class);
        verify(operationLogService).record(captor.capture());
        OperationLog recorded = captor.getValue();
        assertThat(recorded.getModule()).isEqualTo("USER");
        assertThat(recorded.getAction()).isEqualTo("CHANGE_ROLE");
        assertThat(recorded.getTargetType()).isEqualTo("USER");
        assertThat(recorded.getTargetId()).isEqualTo("42");
        assertThat(recorded.getResult()).isEqualTo("SUCCESS");
        assertThat(recorded.getOperatorUserId()).isEqualTo(1L);
        assertThat(recorded.getTraceId()).isEqualTo("trace-audit-001");
        assertThat(recorded.getIpAddress()).isEqualTo("10.0.0.8");
        assertThat(recorded.getUserAgent()).isEqualTo("JUnit-Test-Agent");
        assertThat(recorded.getDetailJson()).contains("42", "ADMIN").doesNotContain("JUnit-Test-Agent");
        assertThat(recorded.getCreatedAt()).isNotNull();
    }

    @Test
    @DisplayName("成功执行：通过 SpEL #result?.reservationId 从返回值提取 targetId")
    void aroundExtractsTargetIdFromReturnValue() throws Throwable {
        Method method = SampleTarget.class.getDeclaredMethod("createReservation", Long.class);
        AuditLog auditLog = method.getAnnotation(AuditLog.class);
        ProceedingJoinPoint point = mockJoinPoint(method, new Object[]{10L});
        ReservationVO vo = ReservationVO.builder().reservationId(999L).build();
        when(point.proceed()).thenReturn(vo);

        Object ret = aspect.around(point, auditLog);

        assertThat(ret).isSameAs(vo);
        ArgumentCaptor<OperationLog> captor = ArgumentCaptor.forClass(OperationLog.class);
        verify(operationLogService).record(captor.capture());
        assertThat(captor.getValue().getTargetId()).isEqualTo("999");
        assertThat(captor.getValue().getResult()).isEqualTo("SUCCESS");
    }

    @Test
    @DisplayName("业务异常：原样抛出异常，同时记录 FAILURE 与错误原因，返回值 SpEL 安全退化为 null")
    void aroundRecordsFailureAndRethrowsException() throws Throwable {
        Method method = SampleTarget.class.getDeclaredMethod("createReservation", Long.class);
        AuditLog auditLog = method.getAnnotation(AuditLog.class);
        ProceedingJoinPoint point = mockJoinPoint(method, new Object[]{10L});
        when(point.proceed()).thenThrow(new BusinessException(ErrorCode.RESERVATION_SLOT_FULL));

        assertThatThrownBy(() -> aspect.around(point, auditLog))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getCode())
                .isEqualTo(ErrorCode.RESERVATION_SLOT_FULL);

        ArgumentCaptor<OperationLog> captor = ArgumentCaptor.forClass(OperationLog.class);
        verify(operationLogService).record(captor.capture());
        OperationLog recorded = captor.getValue();
        assertThat(recorded.getResult()).isEqualTo("FAILURE");
        assertThat(recorded.getTargetId()).isNull();
        assertThat(recorded.getDetailJson()).contains(ErrorCode.RESERVATION_SLOT_FULL.getMessage());
    }

    @Test
    @DisplayName("审计投递异常与非法 SpEL 不影响主业务正常返回")
    void aroundSwallowsAuditErrorsAndInvalidSpel() throws Throwable {
        SecurityContextHolder.getContext().setAuthentication(
                new AnonymousAuthenticationToken("key", "anonymous", List.of(new SimpleGrantedAuthority("ROLE_ANONYMOUS"))));
        Method method = SampleTarget.class.getDeclaredMethod("brokenSpel", Long.class);
        AuditLog auditLog = method.getAnnotation(AuditLog.class);
        ProceedingJoinPoint point = mockJoinPoint(method, new Object[]{7L});
        when(point.proceed()).thenReturn("ok");
        doThrow(new RuntimeException("queue full")).when(operationLogService).record(any());

        Object ret = aspect.around(point, auditLog);

        assertThat(ret).isEqualTo("ok");
        ArgumentCaptor<OperationLog> captor = ArgumentCaptor.forClass(OperationLog.class);
        verify(operationLogService).record(captor.capture());
        assertThat(captor.getValue().getOperatorUserId()).isNull();
        assertThat(captor.getValue().getTargetId()).isNull();
    }

    @Test
    @DisplayName("超长 IP、User-Agent 和 targetId 按表结构列宽截断")
    void aroundTruncatesOversizedFieldsToColumnLimits() throws Throwable {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("1".repeat(60));
        request.addHeader("User-Agent", "u".repeat(600));
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));

        Method method = SampleTarget.class.getDeclaredMethod("updateByStringId", String.class);
        AuditLog auditLog = method.getAnnotation(AuditLog.class);
        ProceedingJoinPoint point = mockJoinPoint(method, new Object[]{"t".repeat(80)});
        when(point.proceed()).thenReturn("ok");

        Object ret = aspect.around(point, auditLog);

        assertThat(ret).isEqualTo("ok");
        ArgumentCaptor<OperationLog> captor = ArgumentCaptor.forClass(OperationLog.class);
        verify(operationLogService).record(captor.capture());
        OperationLog recorded = captor.getValue();
        assertThat(recorded.getIpAddress()).hasSize(45);
        assertThat(recorded.getUserAgent()).hasSize(512);
        assertThat(recorded.getTargetId()).hasSize(64);
    }

    private static ProceedingJoinPoint mockJoinPoint(Method method, Object[] args) {
        ProceedingJoinPoint point = mock(ProceedingJoinPoint.class);
        MethodSignature signature = mock(MethodSignature.class);
        when(point.getSignature()).thenReturn(signature);
        when(signature.getMethod()).thenReturn(method);
        when(point.getArgs()).thenReturn(args);
        return point;
    }

    private static class SampleTarget {

        @AuditLog(module = "USER", operation = "CHANGE_ROLE", targetType = "USER", targetId = "#userId")
        public boolean updateUserRole(Long userId, String role, HttpServletRequest request) {
            return true;
        }

        @AuditLog(module = "RESERVATION", operation = "CREATE", targetType = "RESERVATION", targetId = "#result?.reservationId")
        public ReservationVO createReservation(Long slotId) {
            return null;
        }

        @AuditLog(module = "TEST", operation = "BROKEN", targetId = "#notAValid[Expression")
        public String brokenSpel(Long id) {
            return "ok";
        }

        @AuditLog(module = "TEST", operation = "TRUNCATE", targetId = "#id")
        public String updateByStringId(String id) {
            return "ok";
        }
    }
}
