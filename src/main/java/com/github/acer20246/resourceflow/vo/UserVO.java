package com.github.acer20246.resourceflow.vo;

import com.github.acer20246.resourceflow.common.enums.Status;
import com.github.acer20246.resourceflow.common.enums.UserRole;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 用户信息的响应视图。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserVO {
    /** 用户 ID */
    private Long userId;
    /** 学号 */
    private String studentNumber;
    /** 用户名 */
    private String username;
    /** 手机号 */
    private String phone;
    /** 邮箱 */
    private String email;
    /** 用户角色：USER 或 ADMIN */
    private UserRole role;
    /** 账号状态：ENABLED 或 DISABLED */
    private Status status;
    /** 创建时间 */
    private LocalDateTime createdAt;
    /** 最后更新时间 */
    private LocalDateTime updatedAt;
}
