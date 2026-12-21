package com.github.acer20246.resourceflow.common.utils;

import com.github.acer20246.resourceflow.common.enums.ErrorCode;
import com.github.acer20246.resourceflow.common.exception.BusinessException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * 当前登录用户工具类。
 *
 * <p>{@code JwtAuthenticationFilter} 把用户 ID 作为 principal 放入 SecurityContext，
 * 这里统一读取，避免每个 Controller 重复写强转逻辑。</p>
 */
public final class SecurityUtils {

    private static final String ROLE_ADMIN = "ROLE_ADMIN";

    private SecurityUtils() {
    }

    /**
     * 从 Spring Security 上下文获取当前登录用户 ID。
     *
     * @return 作为认证主体保存的用户 ID
     * @throws BusinessException 当认证信息不存在或认证主体不是用户 ID 时抛出，
     *         错误码为 {@code UNAUTHORIZED}
     */
    public static Long currentUserId() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof Long userId) {
            return userId;
        }
        throw new BusinessException(ErrorCode.UNAUTHORIZED);
    }

    /**
     * 判断当前认证用户是否具有管理员权限。
     *
     * @return 权限列表包含 {@code ROLE_ADMIN} 时返回 {@code true}；
     *         未认证或不具备管理员权限时返回 {@code false}
     */
    public static boolean isAdmin() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null) {
            return false;
        }
        return authentication.getAuthorities().stream()
                .anyMatch(authority -> ROLE_ADMIN.equals(authority.getAuthority()));
    }
}
