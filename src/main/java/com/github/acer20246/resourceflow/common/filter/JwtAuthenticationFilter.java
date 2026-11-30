
package com.github.acer20246.resourceflow.common.filter;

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
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Duration;
import java.util.List;
import java.util.Objects;

@Component
@Slf4j
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {
    public static final String AUTH_CACHE_PREFIX = "auth:user:";
    private static final Duration AUTH_CACHE_TTL = Duration.ofMinutes(5);

    private final JwtUtils jwtUtils;
    private final UserMapper userMapper;
    private final StringRedisTemplate redis;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain) throws ServletException, IOException {

        String authorization = request.getHeader("Authorization");

        // 没有携带 Token：交给 Spring Security 判断是否允许匿名访问
        if (authorization == null || authorization.isBlank()) {
            filterChain.doFilter(request, response);
            return;
        }

        // 只处理 Bearer 认证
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
            Claims claims = jwtUtils.parseJWT(token);

            String subject = claims.getSubject();
            String role = claims.get("role", String.class);
            Integer tokenVersion = claims.get("tokenVersion", Integer.class);

            if (subject == null || subject.isBlank()
                    || role == null || role.isBlank()) {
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

            // 防止覆盖已经建立的认证信息
            if (SecurityContextHolder.getContext().getAuthentication() == null) {
                var authorities = List.of(
                        new SimpleGrantedAuthority("ROLE_" + role)
                );
                var authentication =
                        new UsernamePasswordAuthenticationToken(
                                userId,
                                null,
                                authorities
                        );
                SecurityContextHolder.getContext()
                        .setAuthentication(authentication);
            }
        } catch (Exception e) {
            log.debug("JWT 验证失败，path={}", request.getRequestURI());
            SecurityContextHolder.clearContext();
        }

        filterChain.doFilter(request, response);
    }
    // 3. 先查 Redis，未命中或 Redis 异常降级查 DB 并回写
    private boolean isUserValid(Long userId, Integer tokenVersion) {
        if (tokenVersion == null) {
            return false;
        }
        String key = AUTH_CACHE_PREFIX + userId;
        String expected = Status.ENABLED.name() + ":" + tokenVersion;

        try {
            String cached = redis.opsForValue().get(key);
            if (cached != null) {
                return expected.equals(cached);
            }
        } catch (RuntimeException e) {
            log.warn("读取用户鉴权缓存失败，降级查库: userId={}, error={}", userId, e.toString());
        }

        User user = userMapper.selectById(userId);
        if (user == null || user.getStatus() == null || user.getTokenVersion() == null) {
            return false;
        }

        String value = user.getStatus().name() + ":" + user.getTokenVersion();
        try {
            redis.opsForValue().set(key, value, AUTH_CACHE_TTL);
        } catch (RuntimeException e) {
            log.warn("回写用户鉴权缓存失败: userId={}, error={}", userId, e.toString());
        }
        return expected.equals(value);
    }
}
