package com.github.acer20246.resourceflow.service.impl;

import com.github.acer20246.resourceflow.common.enums.ErrorCode;
import com.github.acer20246.resourceflow.common.enums.Status;
import com.github.acer20246.resourceflow.common.enums.UserRole;
import com.github.acer20246.resourceflow.common.exception.BusinessException;
import com.github.acer20246.resourceflow.common.utils.JwtUtils;
import com.github.acer20246.resourceflow.dto.AuthLoginDTO;
import com.github.acer20246.resourceflow.dto.AuthRegisterDTO;
import com.github.acer20246.resourceflow.entity.User;
import com.github.acer20246.resourceflow.mapper.AuthMapper;
import com.github.acer20246.resourceflow.mapper.UserMapper;
import com.github.acer20246.resourceflow.service.LoginRateLimiter;
import com.github.acer20246.resourceflow.vo.AuthLoginVO;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * {@link AuthServiceImpl} 单元测试：覆盖登录成功/失败、注册成功/重复与登出场景。
 */
@ActiveProfiles({"dev","test"})
@ExtendWith(MockitoExtension.class)
class AuthServiceImplTest {

    private static final String CLIENT_IP = "10.0.0.1";

    @Mock
    private AuthMapper authMapper;

    @Mock
    private LoginRateLimiter loginRateLimiter;

    @Mock
    private JwtUtils jwtUtils;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private UserMapper userMapper;

    @InjectMocks
    private AuthServiceImpl authService;

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private User buildUser() {
        User user = new User();
        user.setUserId(10001L);
        user.setUsername("zhangsan");
        user.setPassword("hashed-password");
        user.setPhone("13800138000");
        user.setRole(UserRole.USER);
        user.setStatus(Status.ENABLED);
        return user;
    }

    @Test
    @DisplayName("登录成功：返回 token、用户 ID 和角色")
    void loginSuccess() {
        // arrange
        User user = buildUser();
        when(loginRateLimiter.check(CLIENT_IP, "zhangsan")).thenReturn(true);
        when(authMapper.getByUsername("zhangsan")).thenReturn(user);
        when(passwordEncoder.matches("Password123", "hashed-password")).thenReturn(true);
        when(jwtUtils.createJWT(10001L, "USER", user.getTokenVersion())).thenReturn("token-abc");

        // act
        AuthLoginVO vo = authService.login(new AuthLoginDTO("zhangsan", "Password123"), CLIENT_IP);

        // assert
        verify(loginRateLimiter).check(CLIENT_IP, "zhangsan");
        assertThat(vo.getToken()).isEqualTo("token-abc");
        assertThat(vo.getUserId()).isEqualTo(10001L);
        assertThat(vo.getUsername()).isEqualTo("zhangsan");
        assertThat(vo.getRole()).isEqualTo(UserRole.USER);
    }

    @Test
    @DisplayName("登录失败：用户不存在时提示用户名或密码错误")
    void loginWithUnknownUsername() {
        // arrange
        when(loginRateLimiter.check(CLIENT_IP, "nobody")).thenReturn(true);
        when(authMapper.getByUsername("nobody")).thenReturn(null);

        // act & assert
        assertThatThrownBy(() -> authService.login(new AuthLoginDTO("nobody", "Password123"), CLIENT_IP))
                .isInstanceOf(BusinessException.class)
                .hasMessage("用户名或密码错误")
                .extracting(e -> ((BusinessException) e).getCode())
                .isEqualTo(ErrorCode.AUTH_BAD_CREDENTIALS);
    }

    @Test
    @DisplayName("登录失败：缺少密码时与错误凭证保持相同 401 契约")
    void loginWithMissingPassword() {
        assertThatThrownBy(() -> authService.login(new AuthLoginDTO("zhangsan", null), CLIENT_IP))
                .isInstanceOf(BusinessException.class)
                .hasMessage("用户名或密码错误")
                .extracting(e -> ((BusinessException) e).getCode())
                .isEqualTo(ErrorCode.AUTH_BAD_CREDENTIALS);
        verify(loginRateLimiter, never()).check(any(), any());
    }

    @Test
    @DisplayName("登录失败：密码错误时提示用户名或密码错误")
    void loginWithWrongPassword() {
        // arrange
        when(loginRateLimiter.check(CLIENT_IP, "zhangsan")).thenReturn(true);
        when(authMapper.getByUsername("zhangsan")).thenReturn(buildUser());
        when(passwordEncoder.matches("WrongPassword", "hashed-password")).thenReturn(false);

        // act & assert
        assertThatThrownBy(() -> authService.login(new AuthLoginDTO("zhangsan", "WrongPassword"), CLIENT_IP))
                .isInstanceOf(BusinessException.class)
                .hasMessage("用户名或密码错误");
    }

    @Test
    @DisplayName("登录失败：被禁用用户提示用户已被禁用")
    void loginWithDisabledUser() {
        // arrange
        User user = buildUser();
        user.setStatus(Status.DISABLED);
        when(loginRateLimiter.check(CLIENT_IP, "zhangsan")).thenReturn(true);
        when(authMapper.getByUsername("zhangsan")).thenReturn(user);
        when(passwordEncoder.matches("Password123", "hashed-password")).thenReturn(true);

        // act & assert
        assertThatThrownBy(() -> authService.login(new AuthLoginDTO("zhangsan", "Password123"), CLIENT_IP))
                .isInstanceOf(BusinessException.class)
                .hasMessage("用户已被禁用");
    }

    @Test
    @DisplayName("登录失败：触发限流时抛出 TOO_MANY_REQUESTS 且不再查询用户")
    void loginRejectedByRateLimiter() {
        when(loginRateLimiter.check(CLIENT_IP, "zhangsan")).thenReturn(false);

        assertThatThrownBy(() -> authService.login(new AuthLoginDTO("zhangsan", "Password123"), CLIENT_IP))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getCode())
                .isEqualTo(ErrorCode.TOO_MANY_REQUESTS);
        verify(authMapper, never()).getByUsername(any());
    }

    @Test
    @DisplayName("注册成功：密码加密、默认角色 USER、状态 ENABLED")
    void registerSuccess() {
        // arrange
        AuthRegisterDTO dto = AuthRegisterDTO.builder()
                .username("zhangsan")
                .password("Password123")
                .phone("13800138000")
                .studentNumber("2026001")
                .build();
        when(authMapper.getByUsername("zhangsan")).thenReturn(null);
        when(passwordEncoder.encode("Password123")).thenReturn("hashed-password");

        // act
        authService.register(dto);

        // assert：校验落库对象
        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(authMapper).insert(captor.capture());
        User saved = captor.getValue();
        assertThat(saved.getUsername()).isEqualTo("zhangsan");
        assertThat(saved.getPassword()).isEqualTo("hashed-password");
        assertThat(saved.getPhone()).isEqualTo("13800138000");
        assertThat(saved.getStudentNumber()).isEqualTo("2026001");
        assertThat(saved.getRole()).isEqualTo(UserRole.USER);
        assertThat(saved.getStatus()).isEqualTo(Status.ENABLED);
        assertThat(saved.getCreatedAt()).isNotNull();
        assertThat(saved.getUpdatedAt()).isEqualTo(saved.getCreatedAt());
    }

    @Test
    @DisplayName("注册成功：空白手机号与学号归一化为 null，避免命中唯一索引冲突")
    void registerNormalizesBlankOptionalFieldsToNull() {
        AuthRegisterDTO dto = AuthRegisterDTO.builder()
                .username("lisi")
                .password("Password123")
                .phone("   ")
                .studentNumber("")
                .build();
        when(authMapper.getByUsername("lisi")).thenReturn(null);
        when(passwordEncoder.encode("Password123")).thenReturn("hashed-password");

        authService.register(dto);

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(authMapper).insert(captor.capture());
        assertThat(captor.getValue().getPhone()).isNull();
        assertThat(captor.getValue().getStudentNumber()).isNull();
    }

    @Test
    @DisplayName("注册失败：用户名已存在时抛出业务异常且不落库")
    void registerWithDuplicateUsername() {
        // arrange
        AuthRegisterDTO dto = AuthRegisterDTO.builder()
                .username("zhangsan")
                .password("Password123")
                .build();
        when(authMapper.getByUsername("zhangsan")).thenReturn(buildUser());

        // act & assert
        assertThatThrownBy(() -> authService.register(dto))
                .isInstanceOf(BusinessException.class)
                .hasMessage("用户名已存在");
        verify(authMapper, never()).insert(any(User.class));
    }

    @Test
    @DisplayName("登出成功：递增 tokenVersion 并清空安全上下文，不依赖鉴权缓存")
    void logoutSuccess() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(
                        10001L, null, List.of(new SimpleGrantedAuthority("ROLE_USER"))));
        when(userMapper.bumpTokenVersion(10001L)).thenReturn(1);

        authService.logout();

        verify(userMapper).bumpTokenVersion(10001L);
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }

    @Test
    @DisplayName("登出失败：未登录时抛出 UNAUTHORIZED 且不更新版本")
    void logoutWhenUnauthenticated() {
        SecurityContextHolder.clearContext();

        assertThatThrownBy(() -> authService.logout())
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getCode())
                .isEqualTo(ErrorCode.UNAUTHORIZED);
        verify(userMapper, never()).bumpTokenVersion(anyLong());
    }

    @Test
    @DisplayName("登出失败：用户不存在时抛出 USER_NOT_FOUND")
    void logoutWhenUserNotFound() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(
                        999L, null, List.of(new SimpleGrantedAuthority("ROLE_USER"))));
        when(userMapper.bumpTokenVersion(999L)).thenReturn(0);

        assertThatThrownBy(() -> authService.logout())
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getCode())
                .isEqualTo(ErrorCode.USER_NOT_FOUND);
    }
}