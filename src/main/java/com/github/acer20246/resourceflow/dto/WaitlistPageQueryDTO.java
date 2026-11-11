package com.github.acer20246.resourceflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;

/**
 * 我的预约分页查询条件。
 *
 * <p>日期区间按预约创建时间过滤，格式为 yyyy-MM-dd。</p>
 */
@Schema(description = "我的预约分页查询条件")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class WaitlistPageQueryDTO {
    @Schema(description = "候补状态，不传则查询全部")
    private String status;
    private Integer page;
    private Integer pageSize;
}
