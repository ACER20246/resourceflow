package com.github.acer20246.resourceflow.service.impl;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.github.acer20246.resourceflow.common.enums.ErrorCode;
import com.github.acer20246.resourceflow.common.enums.Status;
import com.github.acer20246.resourceflow.common.enums.UserRole;
import com.github.acer20246.resourceflow.common.exception.BusinessException;
import com.github.acer20246.resourceflow.dto.UserDTO;
import com.github.acer20246.resourceflow.entity.User;
import com.github.acer20246.resourceflow.mapper.UserMapper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** {@link UserServiceImpl} 核心安全与约束单元测试：管理员保护、令牌失效与唯一键冲突。 */
@ExtendWith(MockitoExtension.class)
class UserServiceImplTest {

    @Mock
    private UserMapper userMapper;

    @InjectMocks
    private UserServiceImpl userService;

    @BeforeAll
    static void initTableInfo() {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""), User.class);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private User buildUser() {
        User user = new User();
        user.setUserId(10001L);
        user.setUsername("zhangsan");
        user.setRole(UserRole.USER);
        user.setStatus(Status.ENABLED);
        return user;
    }

    @Test
    @DisplayName("修改用户信息：空白手机号归一化为 null，仅更新允许字段")
    void updateUserNormalizesBlankFields() {
        when(userMapper.updateById(any(User.class))).thenReturn(1);
        UserDTO userDTO = UserDTO.builder().email("lisi@example.com").phone("").build();

        assertThat(userService.updateUser(10001L, userDTO)).isTrue();
        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userMapper).updateById(captor.capture());
        assertThat(captor.getValue().getEmail()).isEqualTo("lisi@example.com");
        assertThat(captor.getValue().getPhone()).isNull();
        assertThat(captor.getValue().getUsername()).isNull();
    }

    @Test
    @DisplayName("修改用户信息：唯一字段冲突返回 409，而非 500")
    void updateUserWithDuplicateUniqueField() {
        when(userMapper.updateById(any(User.class))).thenThrow(new DuplicateKeyException("duplicate email"));

        assertThatThrownBy(() -> userService.updateUser(10001L, new UserDTO()))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getCode())
                .isEqualTo(ErrorCode.AUTH_USERNAME_EXISTS);
    }

    @Test
    @DisplayName("删除用户（逻辑停用）：置为 DISABLED 并递增 tokenVersion")
    void deleteUserSuccess() {
        when(userMapper.updateById(any(User.class))).thenReturn(1);

        assertThat(userService.deleteUser(10001L)).isTrue();
        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userMapper).updateById(captor.capture());
        assertThat(captor.getValue().getStatus()).isEqualTo(Status.DISABLED);
        verify(userMapper).bumpTokenVersion(10001L);
        verify(userMapper, never()).deleteById(10001L);
    }

    @Test
    @DisplayName("管理员保护：禁止禁用或降级当前登录的管理员自己")
    void adminCannotDisableOrDemoteSelf() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(1L, null, List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))));

        assertThatThrownBy(() -> userService.changeUserStatus(1L, Status.DISABLED))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("当前登录的管理员");
        assertThatThrownBy(() -> userService.changeUserRole(1L, UserRole.USER))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("当前登录的管理员");
        verify(userMapper, never()).updateById(any(User.class));
    }

    @Test
    @DisplayName("管理员保护：禁止禁用、降级或删除最后一个可用管理员")
    void cannotRemoveLastEnabledAdmin() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(99L, null, List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))));
        User onlyAdmin = buildUser();
        onlyAdmin.setUserId(1L);
        onlyAdmin.setRole(UserRole.ADMIN);
        when(userMapper.selectById(1L)).thenReturn(onlyAdmin);
        when(userMapper.selectCount(any())).thenReturn(1L);

        assertThatThrownBy(() -> userService.changeUserStatus(1L, Status.DISABLED))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("至少需保留一名可用管理员");
        assertThatThrownBy(() -> userService.changeUserRole(1L, UserRole.USER))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("至少需保留一名可用管理员");
        assertThatThrownBy(() -> userService.deleteUser(1L))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("至少需保留一名可用管理员");
        verify(userMapper, never()).updateById(any(User.class));
    }

    @Test
    @DisplayName("普通用户注销自己：允许逻辑停用并递增 tokenVersion")
    void normalUserCanSelfDelete() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(10001L, null, List.of(new SimpleGrantedAuthority("ROLE_USER"))));
        when(userMapper.selectById(10001L)).thenReturn(buildUser());
        when(userMapper.updateById(any(User.class))).thenReturn(1);

        assertThat(userService.deleteUser(10001L)).isTrue();
        verify(userMapper).bumpTokenVersion(10001L);
    }
}
