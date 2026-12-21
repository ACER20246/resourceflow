package com.github.acer20246.resourceflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;

/** 管理员操作审计日志分页查询条件（日期按操作时间过滤，格式 yyyy-MM-dd）。 */
@Schema(description = "管理员操作审计日志分页查询条件")
@Data
@EqualsAndHashCode(callSuper = true)
@NoArgsConstructor
@AllArgsConstructor
public class OperationLogPageQueryDTO extends PageQuery {

    /** 操作用户 ID，精确匹配；为空时不过滤 */
    @Schema(description = "操作用户 ID")
    @Positive(message = "操作用户 ID 必须为正数")
    private Long operatorUserId;

    /** 业务模块，精确匹配（如 USER、RESERVATION、RESOURCE） */
    @Schema(description = "业务模块")
    @Size(max = 64, message = "业务模块长度不能超过 64 个字符")
    private String module;

    /** 操作类型，精确匹配（如 CREATE、CANCEL、CHANGE_ROLE） */
    @Schema(description = "操作类型")
    @Size(max = 64, message = "操作类型长度不能超过 64 个字符")
    private String action;

    /** 操作对象类型，精确匹配（如 USER、RESERVATION） */
    @Schema(description = "操作对象类型")
    @Size(max = 64, message = "操作对象类型长度不能超过 64 个字符")
    private String targetType;

    /** 操作对象 ID，精确匹配 */
    @Schema(description = "操作对象 ID")
    @Size(max = 64, message = "操作对象 ID 长度不能超过 64 个字符")
    private String targetId;

    /** 链路追踪 ID，精确匹配 */
    @Schema(description = "链路追踪 ID")
    @Size(max = 64, message = "traceId 长度不能超过 64 个字符")
    private String traceId;

    /** 操作结果：SUCCESS 或 FAILURE */
    @Schema(description = "操作结果：SUCCESS 或 FAILURE")
    @Pattern(regexp = "(?i)^$|^(SUCCESS|FAILURE)$", message = "操作结果仅支持 SUCCESS 或 FAILURE")
    private String result;

    /** 操作日期下限（含），格式 yyyy-MM-dd */
    @Schema(description = "操作日期起（含），格式 yyyy-MM-dd")
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate startDate;

    /** 操作日期上限（含），格式 yyyy-MM-dd */
    @Schema(description = "操作日期止（含），格式 yyyy-MM-dd")
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate endDate;

    /**
     * 校验操作日期区间是否合法。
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
