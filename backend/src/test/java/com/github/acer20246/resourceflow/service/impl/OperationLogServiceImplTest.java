package com.github.acer20246.resourceflow.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.acer20246.resourceflow.common.enums.ErrorCode;
import com.github.acer20246.resourceflow.common.exception.BusinessException;
import com.github.acer20246.resourceflow.common.result.PageResult;
import com.github.acer20246.resourceflow.config.AsyncConfig;
import com.github.acer20246.resourceflow.dto.OperationLogPageQueryDTO;
import com.github.acer20246.resourceflow.entity.OperationLog;
import com.github.acer20246.resourceflow.mapper.OperationLogMapper;
import com.github.acer20246.resourceflow.vo.OperationLogVO;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.slf4j.MDC;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** {@link OperationLogServiceImpl} 与 {@link AsyncConfig} MDC 透传单元测试。 */
@ExtendWith(MockitoExtension.class)
class OperationLogServiceImplTest {

    @Mock
    private OperationLogMapper operationLogMapper;

    @InjectMocks
    private OperationLogServiceImpl operationLogService;

    @AfterEach
    void tearDown() {
        MDC.clear();
    }

    @Test
    @DisplayName("异步记录：写库异常被内部捕获，不向外抛出")
    void recordSwallowsInsertException() {
        OperationLog logEntity = OperationLog.builder().module("USER").action("DELETE").result("SUCCESS").build();
        when(operationLogMapper.insert(logEntity)).thenThrow(new RuntimeException("db down"));

        assertThatCode(() -> operationLogService.record(logEntity)).doesNotThrowAnyException();
        verify(operationLogMapper).insert(logEntity);
    }

    @Test
    @DisplayName("分页查询：空入参使用默认页码，超过上限时裁剪为 100，并映射 VO")
    @SuppressWarnings("unchecked")
    void listOperationLogsMapsPageAndCapsPageSize() {
        OperationLogPageQueryDTO query = new OperationLogPageQueryDTO();
        query.setPage(2);
        query.setPageSize(500);
        query.setModule("RESERVATION");
        query.setResult("success");

        OperationLog entity = OperationLog.builder()
                .logId(11L)
                .operatorUserId(1L)
                .module("RESERVATION")
                .action("CANCEL")
                .targetType("RESERVATION")
                .targetId("100")
                .traceId("trace-123")
                .result("SUCCESS")
                .createdAt(LocalDateTime.of(2026, 12, 15, 20, 0))
                .build();
        Page<OperationLog> dbPage = new Page<>(2, 100);
        dbPage.setRecords(List.of(entity));
        dbPage.setTotal(1L);
        when(operationLogMapper.selectPage(any(Page.class), any())).thenReturn(dbPage);

        PageResult<OperationLogVO> result = operationLogService.listOperationLogs(query);

        ArgumentCaptor<Page<OperationLog>> pageCaptor = ArgumentCaptor.forClass(Page.class);
        verify(operationLogMapper).selectPage(pageCaptor.capture(), any());
        assertThat(pageCaptor.getValue().getCurrent()).isEqualTo(2L);
        assertThat(pageCaptor.getValue().getSize()).isEqualTo(100L);
        assertThat(result.total()).isEqualTo(1L);
        assertThat(result.records()).hasSize(1);
        assertThat(result.records().getFirst().getLogId()).isEqualTo(11L);
        assertThat(result.records().getFirst().getTraceId()).isEqualTo("trace-123");
    }

    @Test
    @DisplayName("分页查询：开始日期晚于结束日期时抛出参数异常")
    void listOperationLogsRejectsInvalidDateRange() {
        OperationLogPageQueryDTO query = new OperationLogPageQueryDTO();
        query.setStartDate(LocalDate.of(2026, 12, 20));
        query.setEndDate(LocalDate.of(2026, 12, 10));

        assertThatThrownBy(() -> operationLogService.listOperationLogs(query))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getCode())
                .isEqualTo(ErrorCode.BAD_REQUEST);
    }

    @Test
    @DisplayName("审计线程池 TaskDecorator：子线程正确透传 traceId 并在结束后清理 MDC")
    void auditExecutorPropagatesAndClearsTraceId() throws Exception {
        ThreadPoolTaskExecutor executor = (ThreadPoolTaskExecutor) new AsyncConfig().asyncExecutor();
        try {
            MDC.put("traceId", "trace-async-xyz");
            AtomicReference<String> capturedInWorker = new AtomicReference<>();
            CountDownLatch firstDone = new CountDownLatch(1);
            executor.execute(() -> {
                capturedInWorker.set(MDC.get("traceId"));
                firstDone.countDown();
            });
            assertThat(firstDone.await(5, TimeUnit.SECONDS)).isTrue();
            assertThat(capturedInWorker.get()).isEqualTo("trace-async-xyz");

            // 清空主线程 MDC 后再提交任务，确认上一个任务已清理工作线程 MDC，无串号
            MDC.clear();
            AtomicReference<String> secondCaptured = new AtomicReference<>("NOT_RUN");
            CountDownLatch secondDone = new CountDownLatch(1);
            executor.execute(() -> {
                secondCaptured.set(MDC.get("traceId"));
                secondDone.countDown();
            });
            assertThat(secondDone.await(5, TimeUnit.SECONDS)).isTrue();
            assertThat(secondCaptured.get()).isNull();
        } finally {
            executor.shutdown();
        }
    }
}
