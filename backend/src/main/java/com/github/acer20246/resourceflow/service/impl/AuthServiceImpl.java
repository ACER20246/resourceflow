package com.github.acer20246.resourceflow.service.impl;

import com.github.acer20246.resourceflow.common.enums.ErrorCode;
import com.github.acer20246.resourceflow.common.enums.Status;
import com.github.acer20246.resourceflow.common.enums.UserRole;
import com.github.acer20246.resourceflow.common.exception.BusinessException;
import com.github.acer20246.resourceflow.common.utils.JwtUtils;
import com.github.acer20246.resourceflow.common.utils.SecurityUtils;
import com.github.acer20246.resourceflow.dto.AuthLoginDTO;
import com.github.acer20246.resourceflow.dto.AuthRegisterDTO;
import com.github.acer20246.resourceflow.entity.User;
import com.github.acer20246.resourceflow.mapper.AuthMapper;
import com.github.acer20246.resourceflow.mapper.UserMapper;
import com.github.acer20246.resourceflow.service.AuthService;
import com.github.acer20246.resourceflow.service.LoginRateLimiter;
import com.github.acer20246.resourceflow.vo.AuthLoginVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/** 认证服务实现（登录统一返回凭证错误以防枚举用户，登出递增 tokenVersion）。 */
@Service
@Slf4j
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

    private  final AuthMapper authMapper;

    private final JwtUtils jwtUtils;

    private final PasswordEncoder passwordEncoder;

    private final UserMapper userMapper;

    private final LoginRateLimiter loginRateLimiter;

    @Override
    public AuthLoginVO login(AuthLoginDTO loginDTO, String remoteAddr) {
        if (loginDTO == null || loginDTO.getUsername() == null || loginDTO.getUsername().isBlank()
                || loginDTO.getPassword() == null || loginDTO.getPassword().isBlank()) {
            throw new BusinessException(ErrorCode.AUTH_BAD_CREDENTIALS);
        }
        String username = loginDTO.getUsername();
        String password = loginDTO.getPassword();
        log.info("用户登录: {}, IP: {}", username, remoteAddr);
        if (!loginRateLimiter.check(remoteAddr, username)) {
            throw new BusinessException("登录过于频繁，请 1 分钟后再试", ErrorCode.TOO_MANY_REQUESTS);
        }
        User user = authMapper.getByUsername(username);
        if (user == null) {
            // 与密码错误保持相同的外部契约，避免通过 404/401 枚举已注册用户名。
            log.info("登录凭证校验失败: {}", username);
            throw new BusinessException(ErrorCode.AUTH_BAD_CREDENTIALS);
        }
        if (!passwordEncoder.matches(password, user.getPassword())) {
            log.info("密码错误: {}", username);
            throw new BusinessException(ErrorCode.AUTH_BAD_CREDENTIALS);
        }
        if (Status.DISABLED == user.getStatus()) {
            log.info("用户被禁用: {}", username);
            throw new BusinessException(ErrorCode.AUTH_USER_DISABLED);
        }
        String token = jwtUtils.createJWT(user.getUserId(), String.valueOf(user.getRole()), user.getTokenVersion());
        return AuthLoginVO.builder()
                .username(user.getUsername())
                .token(token)
                .userId(user.getUserId())
                .role(user.getRole())
                .build();
    }

    @Override
    public void register(AuthRegisterDTO registerDTO) {
        if (registerDTO == null
                || registerDTO.getUsername() == null || registerDTO.getUsername().isBlank()
                || registerDTO.getPassword() == null || registerDTO.getPassword().isBlank()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST);
        }
        log.info("用户注册: {}", registerDTO.getUsername());
        User user = new User();
        BeanUtils.copyProperties(registerDTO, user);
        user.setPhone(trimToNull(registerDTO.getPhone()));
        user.setStudentNumber(trimToNull(registerDTO.getStudentNumber()));
        if (authMapper.getByUsername(registerDTO.getUsername()) != null) {
            throw new BusinessException(ErrorCode.AUTH_USERNAME_EXISTS);
        }
        LocalDateTime now = LocalDateTime.now();
        user.setCreatedAt(now);
        user.setUpdatedAt(now);
        user.setPassword(passwordEncoder.encode(user.getPassword()));
        user.setRole(UserRole.USER);
        user.setStatus(Status.ENABLED);
        try {
            authMapper.insert(user);
        } catch (DuplicateKeyException e) {
            throw new BusinessException("用户名、学号或手机号已被占用", ErrorCode.AUTH_USERNAME_EXISTS, e);
        }
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void logout() {
        Long userId = SecurityUtils.currentUserId();
        log.info("用户登出: userId={}", userId);
        int rows = userMapper.bumpTokenVersion(userId);
        if (rows == 0) {
            throw new BusinessException(ErrorCode.USER_NOT_FOUND);
        }
        SecurityContextHolder.clearContext();
    }
}
