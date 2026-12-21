package com.github.acer20246.resourceflow.controller;

import com.github.acer20246.resourceflow.common.exception.BusinessException;
import com.github.acer20246.resourceflow.dto.AuthLoginDTO;
import com.github.acer20246.resourceflow.dto.AuthRegisterDTO;
import com.github.acer20246.resourceflow.service.AuthService;
import com.github.acer20246.resourceflow.vo.AuthLoginVO;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

/**
 * 用户认证接口（用户端）。
 *
 * <p>提供 {@code /api/auth} 下的账号注册、用户名密码登录与登出能力；登录按客户端 IP 和用户名的组合进行限流。</p>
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
     * <p>登录前按客户端 IP 与用户名的组合执行防爆破限流；Redis 限流异常时降级放行，
     * 由认证服务继续校验凭据。</p>
     *
     * @param loginDTO 登录请求，包含用户名和密码
     * @param request 当前 HTTP 请求，用于获取客户端 IP
     * @return 登录令牌及用户基础信息
     */
    @PostMapping("/login")
    @Tag(name = "登录", description = "用户登录接口")
    public AuthLoginVO login(@Valid @RequestBody AuthLoginDTO loginDTO, HttpServletRequest request) {
        log.info("用户登录：username={}", loginDTO.getUsername());
        return authService.login(loginDTO, request.getRemoteAddr());
    }

    /**
     * 注册新用户账号，默认角色为普通用户且账号处于启用状态。
     *
     * @param registerDTO 注册请求，包含账号、学号、密码等用户资料
     * @throws BusinessException 当注册参数不合法或用户名、学号已被占用时抛出
     */
    @PostMapping("/register")
    @Tag(name = "注册", description = "用户注册接口")
    public void register(@Valid @RequestBody AuthRegisterDTO registerDTO) {
        log.info("用户注册：username={}", registerDTO.getUsername());
        authService.register(registerDTO);
    }

    /**
     * 退出当前登录状态，通过递增用户令牌版本使此前签发的 JWT 失效。
     *
     * @throws BusinessException 当无法确定当前登录用户或用户不存在时抛出
     */
    @PostMapping("/logout")
    @Tag(name = "登出", description = "用户登出接口")
    public void logout() {
        log.info("用户登出");
        authService.logout();
    }

}
