package com.github.acer20246.resourceflow.vo;

import com.github.acer20246.resourceflow.common.enums.UserRole;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 登录成功后返回的认证信息。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "用户登录返回对象")
public class AuthLoginVO {
    /** 登录用户名 */
    @Schema(description = "用户名")
    private String username;
    /** 后续请求需携带的用户令牌 */
    @Schema(description = "用户令牌")
    private String token;
    /** 当前登录用户 ID */
    @Schema(description = "用户ID")
    private Long userId;
    /** 用户角色，决定可访问的功能范围 */
    @Schema(description = "用户角色")
    private UserRole role;
}
