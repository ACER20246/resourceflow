package com.github.acer20246.resourceflow.controller;

import com.github.acer20246.resourceflow.common.result.Result;
import com.github.acer20246.resourceflow.dto.AuthLoginDTO;
import com.github.acer20246.resourceflow.dto.AuthRegisterDTO;
import com.github.acer20246.resourceflow.service.AuthService;
import com.github.acer20246.resourceflow.vo.AuthLoginVO;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

@Slf4j
@RestController
@RequestMapping("/api/auth")
@Tag(name = "用户相关接口", description = "用户相关接口")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @PostMapping("/login")
    @Tag(name = "登录", description = "用户登录接口")
    public AuthLoginVO login(@RequestBody AuthLoginDTO loginDTO) {
        log.info("用户登录：username={}", loginDTO.getUsername());
        return authService.login(loginDTO);
    }

    @PostMapping("/register")
    @Tag(name = "注册", description = "用户注册接口")
    public void register(@RequestBody AuthRegisterDTO registerDTO) {
        log.info("用户注册：username={}", registerDTO.getUsername());
        authService.register(registerDTO);
    }

    @PostMapping("/logout")
    @Tag(name = "登出", description = "用户登出接口")
    public void logout() {
        log.info("用户登出");
        authService.logout();
    }

}
