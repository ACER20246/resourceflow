package com.github.acer20246.resourceflow.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.github.acer20246.resourceflow.common.enums.Status;
import com.github.acer20246.resourceflow.common.enums.UserRole;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 用户实体，对应 {@code user} 表。
 *
 * <p>保存登录账号、角色和账号状态；用户名、学号、手机号、邮箱在库中均有唯一约束。</p>
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class User {
    /** 用户 ID，数据库自增主键 */
    @TableId(value = "user_id", type = IdType.AUTO)
    private Long userId;
    /** 学号或工号，可为空，非空时唯一 */
    private String studentNumber;
    /** 登录用户名，不能为空且唯一 */
    private String username;
    /** 手机号，可为空，非空时唯一 */
    private String phone;
    /** 邮箱，可为空，非空时唯一 */
    private String email;
    /** 加密后的密码，不能为空 */
    private String password;
    /** 用户角色：USER/ADMIN */
    private UserRole role;
    /** 账号状态：ENABLED/DISABLED */
    private Status status;
    /** 令牌版本，登出、禁用或角色变更时递增，使旧 JWT 失效 */
    private Integer tokenVersion;
    /** 创建时间 */
    private LocalDateTime createdAt;
    /** 更新时间 */
    private LocalDateTime updatedAt;
}
