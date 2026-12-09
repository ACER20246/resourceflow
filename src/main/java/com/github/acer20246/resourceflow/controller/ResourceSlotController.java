package com.github.acer20246.resourceflow.controller;
import com.github.acer20246.resourceflow.common.result.PageResult;
import com.github.acer20246.resourceflow.dto.ResourceSlotPageDTO;
import com.github.acer20246.resourceflow.entity.ResourceSlot;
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
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.Date;

/**
 * 资源时段查询接口（用户端）。
 *
 * <p>基础路径 {@code /api/resources}，允许匿名访问，用于分页浏览时段
 * 以及按研修室和日期查看当天可预约时段。</p>
 */
@Validated
@RestController
@RequestMapping("/api/resources")
@RequiredArgsConstructor
@Slf4j
public class ResourceSlotController {
    private final ResourceSlotService resourceSlotService;

    /**
     * 分页查询资源时段列表。
     *
     * @param pageDTO 查询条件，字段为空表示不参与过滤
     * @return 时段分页结果
     */
    @GetMapping("/slots")
    public PageResult<ResourceSlotVO> getSlots(@Valid ResourceSlotPageDTO pageDTO) {
        log.info("获取资源时段: {}", pageDTO);
        return resourceSlotService.getSlots(pageDTO);
    }

    /**
     * 查询指定研修室某一天的全部时段。
     *
     * @param resourceId 研修室 ID
     * @param date       查询日期，作为查询参数传入
     * @return 该研修室当天的时段视图
     */
    @GetMapping("/{resourceId}/slots")
    public SlotVO getSlotsByResourceIdAndDate(
            @PathVariable @Positive(message = "资源 ID 必须为正数") Long resourceId, LocalDate date) {
        log.info("获取资源时段通过资源ID: {}", resourceId);
        return resourceSlotService.getSlotsByResourceIdAndDate(resourceId, date);
    }

}
