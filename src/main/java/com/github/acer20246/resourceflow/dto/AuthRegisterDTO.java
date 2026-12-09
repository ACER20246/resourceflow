package com.github.acer20246.resourceflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 注册请求参数，用于创建普通用户账号。
 */
@Data
@Schema(description = "用户注册DTO")
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AuthRegisterDTO {
    /** 登录账号，必填且不可重复 */
    @Schema(description = "用户名")
    @NotBlank(message = "用户名不能为空")
    @Size(max = 16, message = "用户名长度必须16 个字符以内")
    private String username;

    /** 登录密码，必填 */
    @Schema(description = "密码")
    @NotBlank(message = "密码不能为空")
    @Size(min = 6, max = 20, message = "密码长度必须在 6 到 20 个字符之间")
    private String password;

    /** 联系方式，可为空 */
    @Schema(description = "手机号")
    @Size(max = 20, message = "手机号长度不能超过 20 个字符")
    @Pattern(regexp = "^$|^1[3-9]\\d{9}$", message = "手机号格式不正确")
    private String phone;

    /** 学号，可为空，用于预约和候补时的身份识别 */
    @Schema(description = "学号")
    @Size(max = 16, message = "学号长度不能超过 16 个字符")
    private String studentNumber;
}
