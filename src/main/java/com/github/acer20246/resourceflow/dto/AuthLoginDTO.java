package com.github.acer20246.resourceflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 登录请求参数，用于用户名和密码登录。
 */
@Data
@Schema(description = "用户登录DTO")
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AuthLoginDTO {

    /** 登录账号，必填，需与注册时填写的用户名一致 */
    @Schema(description = "用户名")
    @NotBlank(message = "用户名不能为空")
    @Size(max = 16, message = "用户名长度不能超过 16 个字符")
    private String username;

    /** 登录密码，必填，由服务端校验 */
    @Schema(description = "密码")
    @NotBlank(message = "密码不能为空")
    @Size(min = 6, max = 20, message = "密码长度必须在6到20个字符之间")
    private String password;
}
