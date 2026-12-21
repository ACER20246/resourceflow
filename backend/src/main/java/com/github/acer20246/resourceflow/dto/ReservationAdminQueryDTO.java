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

/** 管理员预约分页查询条件（日期按创建时间过滤，格式 yyyy-MM-dd）。 */
@Schema(description = "管理员预约分页查询条件")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ReservationAdminQueryDTO extends PageQuery {

    /** 预约状态，精确匹配；为空时查询全部状态 */
    @Schema(description = "预约状态，不传则查询全部")
    private ReservationStatus status;

    /** 预约人的学号或工号，精确匹配；为空时不过滤 */
    @Schema(description = "学号/工号，精确匹配，不传则查询全部")
    @Size(max = 16, message = "学号/工号长度不能超过 16 个字符")
    private String studentNumber;

    /** 研修室名称，支持模糊匹配；为空时查询全部研修室 */
    @Schema(description = "研修室名称，模糊匹配，不传则查询全部")
    @Size(max = 16, message = "研修室名称长度不能超过 16 个字符")
    private String resourceName;

    /** 预约创建日期下限（含），格式 yyyy-MM-dd；为空时不限制起始日期 */
    @Schema(description = "创建时间起（含），格式 yyyy-MM-dd")
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate startDate;

    /** 预约创建日期上限（含），格式 yyyy-MM-dd；为空时不限制结束日期 */
    @Schema(description = "创建时间止（含），格式 yyyy-MM-dd")
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate endDate;

    /**
     * 校验创建日期区间是否合法。
     *
     * @return 任一边界为空或开始日期不晚于结束日期时返回 {@code true}，否则返回 {@code false}
     */
    @AssertTrue(message = "开始日期不能晚于结束日期")
    public boolean isDateRangeValid() {
        if (startDate == null || endDate == null) {
            return true;
        }
        return !startDate.isAfter(endDate);
    }
}