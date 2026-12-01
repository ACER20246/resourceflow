package com.github.acer20246.resourceflow.service.Impl;

import com.github.acer20246.resourceflow.common.enums.ErrorCode;
import com.github.acer20246.resourceflow.common.enums.Status;
import com.github.acer20246.resourceflow.common.enums.UserRole;
import com.github.acer20246.resourceflow.common.exception.BusinessException;
import com.github.acer20246.resourceflow.common.utils.JwtUtils;
import com.github.acer20246.resourceflow.dto.AuthLoginDTO;
import com.github.acer20246.resourceflow.dto.AuthRegisterDTO;
import com.github.acer20246.resourceflow.entity.User;
import com.github.acer20246.resourceflow.mapper.AuthMapper;
import com.github.acer20246.resourceflow.service.AuthService;
import com.github.acer20246.resourceflow.vo.AuthLoginVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

@Service
@Slf4j
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

    private  final AuthMapper authMapper;

    private final JwtUtils jwtUtils;

    private final PasswordEncoder passwordEncoder;

    @Override
    public AuthLoginVO login(AuthLoginDTO loginDTO) {
        log.info("用户登录: {}", loginDTO.getUsername());
        String username = loginDTO.getUsername();
        String password = loginDTO.getPassword();

        User user = authMapper.getByUsername(username);

        //处理各种问题
        if (user == null) {
            log.info("用户不存在: {}", username);
            throw new BusinessException(ErrorCode.USER_NOT_FOUND);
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
                .token(token) // 这里应该生成一个实际的token
                .userId(user.getUserId())
                .role(String.valueOf(user.getRole()))
                .build();
    }

    @Override
    public void register(AuthRegisterDTO registerDTO) {
        if (registerDTO == null
                || registerDTO.getUsername() == null || registerDTO.getUsername().isBlank()
                || registerDTO.getPassword() == null || registerDTO.getPassword().isBlank()) {
            throw new BusinessException("用户名或密码不能为空", ErrorCode.BAD_REQUEST);
        }
        log.info("用户注册: {}", registerDTO.getUsername());
        // 实现注册逻辑
        User user = new User();
        BeanUtils.copyProperties(registerDTO, user);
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
            throw new BusinessException("用户名、手机号或学号已被注册", ErrorCode.AUTH_USERNAME_EXISTS, e);
        }
    }
}
