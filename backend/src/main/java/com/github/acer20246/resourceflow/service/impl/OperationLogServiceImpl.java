package com.github.acer20246.resourceflow.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.acer20246.resourceflow.common.enums.ErrorCode;
import com.github.acer20246.resourceflow.common.exception.BusinessException;
import com.github.acer20246.resourceflow.common.result.PageResult;
import com.github.acer20246.resourceflow.dto.OperationLogPageQueryDTO;
import com.github.acer20246.resourceflow.entity.OperationLog;
import com.github.acer20246.resourceflow.mapper.OperationLogMapper;
import com.github.acer20246.resourceflow.service.OperationLogService;
import com.github.acer20246.resourceflow.vo.OperationLogVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;

/** 操作审计日志服务实现（异步写入隔离主链路，管理端按多维度索引分页检索）。 */
@Service
@RequiredArgsConstructor
@Slf4j
public class OperationLogServiceImpl implements OperationLogService {

    private static final long MAX_PAGE_SIZE = 100;

    private final OperationLogMapper operationLogMapper;

    @Override
    @Async("auditExecutor")
    public void record(OperationLog operationLog) {
        try {
            operationLogMapper.insert(operationLog);
        } catch (Exception e) {
            log.warn("写操作日志失败: {}", e.getMessage());
        }
    }

    @Override
    public PageResult<OperationLogVO> listOperationLogs(OperationLogPageQueryDTO queryDTO) {
        OperationLogPageQueryDTO safeQuery = queryDTO != null ? queryDTO : new OperationLogPageQueryDTO();
        long pageNum = safeQuery.getPage() == null || safeQuery.getPage() < 1 ? 1 : safeQuery.getPage();
        long rawPageSize = safeQuery.getPageSize() == null || safeQuery.getPageSize() < 1 ? 10 : safeQuery.getPageSize();
        long pageSize = Math.min(rawPageSize, MAX_PAGE_SIZE);

        LocalDate startDate = safeQuery.getStartDate();
        LocalDate endDate = safeQuery.getEndDate();
        if (startDate != null && endDate != null && startDate.isAfter(endDate)) {
            throw new BusinessException("开始日期不能晚于结束日期", ErrorCode.BAD_REQUEST);
        }

        String module = trimToNull(safeQuery.getModule());
        String action = trimToNull(safeQuery.getAction());
        String targetType = trimToNull(safeQuery.getTargetType());
        String targetId = trimToNull(safeQuery.getTargetId());
        String traceId = trimToNull(safeQuery.getTraceId());
        String result = trimToNull(safeQuery.getResult());
        if (result != null) {
            result = result.toUpperCase(Locale.ROOT);
        }
        LocalDateTime from = startDate == null ? null : startDate.atStartOfDay();
        LocalDateTime to = endDate == null ? null : endDate.plusDays(1).atStartOfDay();

        Page<OperationLog> page = new Page<>(pageNum, pageSize);
        LambdaQueryWrapper<OperationLog> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(safeQuery.getOperatorUserId() != null, OperationLog::getOperatorUserId, safeQuery.getOperatorUserId())
                .eq(module != null, OperationLog::getModule, module)
                .eq(action != null, OperationLog::getAction, action)
                .eq(targetType != null, OperationLog::getTargetType, targetType)
                .eq(targetId != null, OperationLog::getTargetId, targetId)
                .eq(traceId != null, OperationLog::getTraceId, traceId)
                .eq(result != null, OperationLog::getResult, result)
                .ge(from != null, OperationLog::getCreatedAt, from)
                .lt(to != null, OperationLog::getCreatedAt, to)
                .orderByDesc(OperationLog::getCreatedAt, OperationLog::getLogId);

        Page<OperationLog> resultPage = operationLogMapper.selectPage(page, wrapper);
        List<OperationLogVO> records = resultPage.getRecords() == null
                ? List.of()
                : resultPage.getRecords().stream().map(this::toVO).toList();
        return new PageResult<>(records, resultPage.getCurrent(), resultPage.getSize(), resultPage.getTotal());
    }

    private OperationLogVO toVO(OperationLog logEntity) {
        return OperationLogVO.builder()
                .logId(logEntity.getLogId())
                .operatorUserId(logEntity.getOperatorUserId())
                .operatorUsername(logEntity.getOperatorUsername())
                .module(logEntity.getModule())
                .action(logEntity.getAction())
                .targetType(logEntity.getTargetType())
                .targetId(logEntity.getTargetId())
                .requestId(logEntity.getRequestId())
                .traceId(logEntity.getTraceId())
                .result(logEntity.getResult())
                .detailJson(logEntity.getDetailJson())
                .ipAddress(logEntity.getIpAddress())
                .userAgent(logEntity.getUserAgent())
                .createdAt(logEntity.getCreatedAt())
                .build();
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
