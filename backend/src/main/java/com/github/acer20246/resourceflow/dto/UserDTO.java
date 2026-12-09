package com.github.acer20246.resourceflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 修改用户资料的请求参数。
 */
@Builder
@Schema(description = "用户DTO")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class UserDTO {
    /** 用户名 */
    @Schema(description = "用户名")
    @Size(max = 16, message = "用户名长度必须16 个字符以内")
    private String username;

    /** 学号，用于预约和候补时的身份识别 */
    @Schema(description = "学号")
    @Size(max = 16, message = "学号长度不能超过 16 个字符")
    private String studentNumber;

    /** 邮箱 */
    @Schema(description = "邮箱")
    @Email(message = "邮箱格式不正确")
    @Size(max = 32, message = "邮箱长度不能超过 32 个字符")
    private String email;

    /** 手机号 */
    @Schema(description = "手机号")
    @Size(max = 20, message = "手机号长度不能超过 20 个字符")
    @Pattern(regexp = "^$|^1[3-9]\\d{9}$", message = "手机号格式不正确")
    private String phone;
}
