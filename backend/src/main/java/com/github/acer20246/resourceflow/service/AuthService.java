package com.github.acer20246.resourceflow.service;

import com.github.acer20246.resourceflow.dto.AuthLoginDTO;
import com.github.acer20246.resourceflow.dto.AuthRegisterDTO;
import com.github.acer20246.resourceflow.vo.AuthLoginVO;

/**
 * 认证服务，负责用户登录、注册与登出。
 *
 * <p>登录成功后签发包含用户身份与令牌版本的 JWT；登出通过递增令牌版本使已签发令牌失效。</p>
 */
public interface AuthService {

    /**
     * 校验用户名和密码并签发登录令牌。
     *
     * <p>为避免暴露账号是否存在，用户名不存在与密码错误使用统一的认证失败提示。</p>
     *
     * @param loginDTO   登录请求，包含用户名和密码
     * @param remoteAddr 客户端 IP 地址
     * @return 登录结果，包含访问令牌及用户基础信息
     */
    AuthLoginVO login(AuthLoginDTO loginDTO, String remoteAddr);

    /**
     * 注册新用户，默认角色为 {@code USER}、状态为 {@code ENABLED}。
     *
     * @param registerDTO 注册请求，包含账号、学号、密码等用户资料
     */
    void register(AuthRegisterDTO registerDTO);

    /**
     * 登出当前登录用户，递增其令牌版本，使此前签发的 JWT 全部失效。
     */
    void logout();
}
