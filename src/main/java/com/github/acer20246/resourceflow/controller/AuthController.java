package com.github.acer20246.resourceflow.controller;

import com.github.acer20246.resourceflow.common.result.Result;
import com.github.acer20246.resourceflow.dto.AuthLoginDTO;
import com.github.acer20246.resourceflow.dto.AuthRegisterDTO;
import com.github.acer20246.resourceflow.service.AuthService;
import com.github.acer20246.resourceflow.vo.AuthLoginVO;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

/**
 * 用户认证接口（用户端）。
 *
 * <p>基础路径 {@code /api/auth}。登录和注册允许匿名访问，登出需要已登录；
 * 本类只负责账号的登录、注册与登出，不涉及用户资料维护。</p>
 */
@Slf4j
@RestController
@RequestMapping("/api/auth")
@Tag(name = "用户相关接口", description = "用户相关接口")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    /**
     * 使用用户名和密码登录。
     *
     * @param loginDTO 登录凭据
     * @return 登录结果，包含后续请求所需的令牌信息
     */
    @PostMapping("/login")
    @Tag(name = "登录", description = "用户登录接口")
    public AuthLoginVO login(@Valid @RequestBody AuthLoginDTO loginDTO) {
        log.info("用户登录：username={}", loginDTO.getUsername());
        return authService.login(loginDTO);
    }

    /**
     * 注册新用户账号。
     *
     * @param registerDTO 注册信息，包含用户名、密码等
     */
    @PostMapping("/register")
    @Tag(name = "注册", description = "用户注册接口")
    public void register(@Valid @RequestBody AuthRegisterDTO registerDTO) {
        log.info("用户注册：username={}", registerDTO.getUsername());
        authService.register(registerDTO);
    }

    /**
     * 退出当前登录状态。
     */
    @PostMapping("/logout")
    @Tag(name = "登出", description = "用户登出接口")
    public void logout() {
        log.info("用户登出");
        authService.logout();
    }

}
