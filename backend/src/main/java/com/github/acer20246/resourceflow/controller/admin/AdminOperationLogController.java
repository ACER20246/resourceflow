package com.github.acer20246.resourceflow.controller.admin;

import com.github.acer20246.resourceflow.common.result.PageResult;
import com.github.acer20246.resourceflow.dto.OperationLogPageQueryDTO;
import com.github.acer20246.resourceflow.service.OperationLogService;
import com.github.acer20246.resourceflow.vo.OperationLogVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 管理员操作审计日志接口。
 *
 * <p>提供 {@code /api/admin/operation-logs} 下的多维度审计日志分页检索能力，由安全配置限定为 ADMIN 访问。</p>
 */
@Validated
@Slf4j
@RestController
@RequestMapping("/api/admin/operation-logs")
@Tag(name = "管理员-审计日志接口", description = "管理员分页查询系统操作审计日志")
@RequiredArgsConstructor
public class AdminOperationLogController {

    private final OperationLogService operationLogService;

    /**
     * 分页查询操作审计日志。
     *
     * @param queryDTO 分页及模块、动作、操作人、traceId、结果、时间区间等过滤条件
     * @return 操作审计日志分页结果，按操作时间倒序排列
     */
    @Operation(summary = "管理员分页查询操作审计日志", description = "支持按操作人、模块、动作、对象、traceId、结果和日期范围过滤")
    @GetMapping
    public PageResult<OperationLogVO> listOperationLogs(@Valid OperationLogPageQueryDTO queryDTO) {
        log.info("管理员查询操作审计日志: {}", queryDTO);
        return operationLogService.listOperationLogs(queryDTO);
    }
}
