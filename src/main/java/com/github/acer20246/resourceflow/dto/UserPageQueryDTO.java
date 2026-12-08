package com.github.acer20246.resourceflow.dto;

import com.github.acer20246.resourceflow.common.enums.Status;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Builder
@Schema(description = "用户分页查询DTO")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class UserPageQueryDTO extends PageQuery{
    @Schema(description = "姓名")
    private String username;

    @Schema(description = "学号")
    private String studentNumber;

    @Schema(description = "账号状态")
    private Status status;
}
