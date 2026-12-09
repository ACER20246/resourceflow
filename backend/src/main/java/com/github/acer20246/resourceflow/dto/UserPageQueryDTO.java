package com.github.acer20246.resourceflow.dto;

import com.github.acer20246.resourceflow.common.enums.Status;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 用户分页查询条件，各字段均可选，为空时不过滤该条件。
 */
@Builder
@Schema(description = "用户分页查询DTO")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class UserPageQueryDTO extends PageQuery{
    /** 用户名，支持模糊匹配 */
    @Schema(description = "姓名")
    @Size(max = 16, message = "用户名长度不能超过 16 个字符")
    private String username;

    /** 学号，精确匹配 */
    @Schema(description = "学号")
    @Size(max = 16, message = "学号长度不能超过 16 个字符")
    private String studentNumber;

    /** 账号状态，精确匹配 */
    @Schema(description = "账号状态")
    private Status status;
}
