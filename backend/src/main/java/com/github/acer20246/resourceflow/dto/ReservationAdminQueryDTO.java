package com.github.acer20246.resourceflow.dto;

import com.github.acer20246.resourceflow.common.enums.ReservationStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;

/**
 * 管理员预约分页查询条件。
 *
 * <p>日期区间按预约创建时间过滤，格式为 yyyy-MM-dd。</p>
 */
@Schema(description = "管理员预约分页查询条件")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ReservationAdminQueryDTO extends PageQuery {

    @Schema(description = "预约状态，不传则查询全部")
    private ReservationStatus status;

    @Schema(description = "学号/工号，精确匹配，不传则查询全部")
    @Size(max = 16, message = "学号/工号长度不能超过 16 个字符")
    private String studentNumber;

    @Schema(description = "研修室名称，模糊匹配，不传则查询全部")
    @Size(max = 16, message = "研修室名称长度不能超过 16 个字符")
    private String resourceName;

    @Schema(description = "创建时间起（含），格式 yyyy-MM-dd")
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate startDate;

    @Schema(description = "创建时间止（含），格式 yyyy-MM-dd")
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate endDate;

    /**
     * 校验创建时间区间是否合法。
     *
     * @return 任一端为空或开始日期不晚于结束日期时返回 true
     */
    @AssertTrue(message = "开始日期不能晚于结束日期")
    public boolean isDateRangeValid() {
        if (startDate == null || endDate == null) {
            return true;
        }
        return !startDate.isAfter(endDate);
    }
}