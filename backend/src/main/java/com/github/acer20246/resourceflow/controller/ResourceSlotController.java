package com.github.acer20246.resourceflow.controller;
import com.github.acer20246.resourceflow.common.result.PageResult;
import com.github.acer20246.resourceflow.dto.ResourceSlotPageDTO;
import com.github.acer20246.resourceflow.service.ResourceSlotService;
import com.github.acer20246.resourceflow.vo.ResourceSlotVO;
import com.github.acer20246.resourceflow.vo.SlotVO;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

/**
 * 资源时段查询接口（用户端）。
 *
 * <p>提供 {@code /api/resources} 下的时段分页查询，以及按资源和日期查询当日时段的只读能力。</p>
 */
@Validated
@RestController
@RequestMapping("/api/resources")
@RequiredArgsConstructor
@Slf4j
public class ResourceSlotController {
    private final ResourceSlotService resourceSlotService;

    /**
     * 按研修室、日期、起止时间和状态分页查询时段。
     *
     * @param pageDTO 分页参数与可选筛选条件
     * @return 按日期、开始时间和时段 ID 升序排列的时段分页结果
     */
    @GetMapping("/slots")
    public PageResult<ResourceSlotVO> getSlots(@Valid ResourceSlotPageDTO pageDTO) {
        log.info("获取资源时段: {}", pageDTO);
        return resourceSlotService.getSlots(pageDTO);
    }

    /**
     * 查询指定研修室某一天的全部时段。
     *
     * @param resourceId 研修室资源 ID，必须为正数
     * @param date 查询日期，格式为 ISO-8601 日期；缺省时默认查询当天
     * @return 包含研修室、日期及当日时段列表的视图，时段按开始时间升序排列
     */
    @GetMapping("/{resourceId}/slots")
    public SlotVO getSlotsByResourceIdAndDate(
            @PathVariable @Positive(message = "资源 ID 必须为正数") Long resourceId,
            @RequestParam(required = false) LocalDate date) {
        LocalDate queryDate = date == null ? LocalDate.now() : date;
        log.info("获取资源时段通过资源ID: resourceId={}, date={}", resourceId, queryDate);
        return resourceSlotService.getSlotsByResourceIdAndDate(resourceId, queryDate);
    }

}
