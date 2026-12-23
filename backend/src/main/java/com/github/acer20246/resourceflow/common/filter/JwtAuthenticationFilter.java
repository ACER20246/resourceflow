package com.github.acer20246.resourceflow.common.filter;

import com.github.acer20246.resourceflow.chaos.ChaosManager;
import com.github.acer20246.resourceflow.common.enums.Status;
import com.github.acer20246.resourceflow.common.utils.JwtUtils;
import com.github.acer20246.resourceflow.entity.User;
import com.github.acer20246.resourceflow.mapper.UserMapper;
import io.jsonwebtoken.Claims;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;
import java.util.Objects;

/**
 * JWT 认证过滤器：解析请求头中的令牌，校验用户状态与令牌版本后写入 SecurityContext。
 *
 * <p>令牌无效时仅清空认证信息并继续过滤链，由 Spring Security 统一返回 401。</p>
 */
@Component
@Slf4j
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtUtils jwtUtils;
    private final UserMapper userMapper;
    private final ChaosManager chaosManager;

    /**
     * 解析 {@code Authorization: Bearer} 请求头并建立当前请求的安全认证上下文。
     *
     * <p>令牌解析成功后，还会按用户主键检查用户状态和令牌版本。未携带令牌时直接放行，
     * 由授权规则决定是否允许匿名访问；令牌无效、用户禁用或版本不匹配时清空认证信息，
     * 由 Spring Security 统一生成 401 响应。</p>
     *
     * @param request 当前 HTTP 请求
     * @param response 当前 HTTP 响应
     * @param filterChain 后续过滤器链
     * @throws ServletException 当后续过滤器处理发生 Servlet 异常时抛出
     * @throws IOException 当后续过滤器处理发生 I/O 异常时抛出
     */
    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        String authorization = request.getHeader("Authorization");

        // 没有携带 Token：交给 Spring Security 判断是否允许匿名访问
        if (authorization == null || authorization.isBlank()) {
            filterChain.doFilter(request, response);
            return;
        }
        if (!authorization.startsWith("Bearer ")) {
            filterChain.doFilter(request, response);
            return;
        }

        String token = authorization.substring(7).trim();
        if (token.isEmpty()) {
            SecurityContextHolder.clearContext();
            filterChain.doFilter(request, response);
            return;
        }

        try {
            if (chaosManager.isEnabled(ChaosManager.AUTH_FAILURE)) {
                throw new io.jsonwebtoken.security.SignatureException(
                        "JWT signature does not match locally computed signature");
            }
            Claims claims = jwtUtils.parseJWT(token);
            String subject = claims.getSubject();
            String role = claims.get("role", String.class);
            Integer tokenVersion = claims.get("tokenVersion", Integer.class);

            if (subject == null || subject.isBlank() || role == null || role.isBlank()) {
                SecurityContextHolder.clearContext();
                filterChain.doFilter(request, response);
                return;
            }

            Long userId = Long.valueOf(subject);
            if (!isUserValid(userId, tokenVersion)) {
                SecurityContextHolder.clearContext();
                filterChain.doFilter(request, response);
                return;
            }

            if (SecurityContextHolder.getContext().getAuthentication() == null) {
                var authorities = List.of(new SimpleGrantedAuthority("ROLE_" + role));
                var authentication = new UsernamePasswordAuthenticationToken(userId, null, authorities);
                SecurityContextHolder.getContext().setAuthentication(authentication);
            }
        } catch (Exception e) {
            log.warn("JWT 验证失败，path={}, errorType={}, message={}",
                    request.getRequestURI(), e.getClass().getSimpleName(), e.getMessage());
            SecurityContextHolder.clearContext();
        }

        filterChain.doFilter(request, response);
    }

    /**
     * 安全敏感状态直接按用户主键查库，不使用鉴权缓存。
     * 登出、禁用和角色变更会递增 tokenVersion，因此旧令牌在事务提交后立即失效，
     * 不会出现旧请求在缓存删除后重新回填旧版本的问题。
     */
    private boolean isUserValid(Long userId, Integer tokenVersion) {
        if (tokenVersion == null) {
            return false;
        }
        User user = userMapper.selectById(userId);
        return user != null
                && user.getStatus() == Status.ENABLED
                && Objects.equals(user.getTokenVersion(), tokenVersion);
    }
}
