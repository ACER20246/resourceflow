package com.github.acer20246.resourceflow.service;

import com.github.acer20246.resourceflow.dto.AuthLoginDTO;
import com.github.acer20246.resourceflow.dto.AuthRegisterDTO;
import com.github.acer20246.resourceflow.vo.AuthLoginVO;

/**
 * 认证服务：负责用户登录、注册与登出。
 *
 * <p>登录失败时统一返回“凭证错误”，不区分用户名不存在与密码错误，避免被用来枚举已注册用户。
 * 登出通过递增令牌版本使已签发的 JWT 失效。</p>
 */
public interface AuthService {
    /**
     * 校验用户名和密码并签发登录令牌。
     *
     * @param loginDTO 登录请求，用户名和密码均不能为空
     * @return 登录结果，包含用户名、令牌、用户 ID 和角色
     * @throws com.github.acer20246.resourceflow.common.exception.BusinessException
     *         凭据错误或用户已被禁用时抛出
     */
    AuthLoginVO login(AuthLoginDTO loginDTO);

    /**
     * 注册新用户，默认角色为普通用户、状态为启用。
     *
     * @param registerDTO 注册请求，用户名和密码均不能为空
     * @throws com.github.acer20246.resourceflow.common.exception.BusinessException
     *         用户名、手机号或学号已被占用时抛出
     */
    void register(AuthRegisterDTO registerDTO);

    /**
     * 登出当前登录用户，使其已签发的令牌立即失效。
     *
     * @throws com.github.acer20246.resourceflow.common.exception.BusinessException
     *         当前登录用户不存在时抛出
     */
    void logout();
}