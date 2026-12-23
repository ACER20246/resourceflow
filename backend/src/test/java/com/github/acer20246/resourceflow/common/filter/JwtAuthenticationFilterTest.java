package com.github.acer20246.resourceflow.common.filter;

import com.github.acer20246.resourceflow.chaos.ChaosManager;
import com.github.acer20246.resourceflow.common.enums.Status;
import com.github.acer20246.resourceflow.common.utils.JwtUtils;
import com.github.acer20246.resourceflow.entity.User;
import com.github.acer20246.resourceflow.mapper.UserMapper;
import io.jsonwebtoken.Claims;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class JwtAuthenticationFilterTest {

    @Mock
    private JwtUtils jwtUtils;
    @Mock
    private UserMapper userMapper;
    @Mock
    private ChaosManager chaosManager;
    @Mock
    private Claims claims;

    private JwtAuthenticationFilter filter;

    @BeforeEach
    void setUp() {
        filter = new JwtAuthenticationFilter(jwtUtils, userMapper, chaosManager);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("当前 tokenVersion 且账号启用时建立认证，并直接查询用户表")
    void authenticatesCurrentTokenVersion() throws Exception {
        executeFilter(7, user(Status.ENABLED, 7));

        var authentication = SecurityContextHolder.getContext().getAuthentication();
        assertThat(authentication).isNotNull();
        assertThat(authentication.getPrincipal()).isEqualTo(10001L);
        assertThat(authentication.getAuthorities())
                .extracting("authority").containsExactly("ROLE_USER");
    }

    @Test
    @DisplayName("登出或角色变更后，旧 tokenVersion 不再通过认证")
    void rejectsStaleTokenVersion() throws Exception {
        executeFilter(6, user(Status.ENABLED, 7));

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }

    @Test
    @DisplayName("账号禁用后立即拒绝，即使 tokenVersion 仍一致")
    void rejectsDisabledUser() throws Exception {
        executeFilter(7, user(Status.DISABLED, 7));

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }

    private void executeFilter(int tokenVersion, User user) throws Exception {
        when(jwtUtils.parseJWT("valid-token")).thenReturn(claims);
        when(claims.getSubject()).thenReturn("10001");
        when(claims.get("role", String.class)).thenReturn("USER");
        when(claims.get("tokenVersion", Integer.class)).thenReturn(tokenVersion);
        when(userMapper.selectById(10001L)).thenReturn(user);
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Bearer valid-token");

        filter.doFilter(request, new MockHttpServletResponse(), new MockFilterChain());
    }

    private User user(Status status, int tokenVersion) {
        User user = new User();
        user.setUserId(10001L);
        user.setStatus(status);
        user.setTokenVersion(tokenVersion);
        return user;
    }
}
