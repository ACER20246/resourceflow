package com.github.acer20246.resourceflow.service;

import com.github.acer20246.resourceflow.common.enums.Status;
import com.github.acer20246.resourceflow.common.enums.UserRole;
import com.github.acer20246.resourceflow.common.result.PageResult;
import com.github.acer20246.resourceflow.dto.UserDTO;
import com.github.acer20246.resourceflow.dto.UserPageQueryDTO;
import com.github.acer20246.resourceflow.vo.UserVO;

/**
 * 用户服务：提供用户查询、信息修改、状态与角色调整及停用。
 *
 * <p>修改状态、角色和停用用户时会递增令牌版本，使该用户已签发的 JWT 立即失效。</p>
 */
public interface UserService {
    /**
     * 按用户 ID 查询用户信息。
     *
     * @param userId 用户 ID
     * @return 用户信息
     */
    UserVO findByUserId(Long userId);

    /**
     * 修改用户状态；禁用时同时使该用户的令牌失效。
     *
     * @param userId 用户 ID
     * @param status 目标状态，不能为空
     */
    void changeUserStatus(Long userId, Status status);

    /**
     * 分页查询用户，可按用户名、学号和状态过滤。
     *
     * @param queryDTO 分页与筛选条件
     * @return 用户分页结果
     */
    PageResult<UserVO> listUsers(UserPageQueryDTO queryDTO);

    /**
     * 修改用户信息。
     *
     * @param userId  用户 ID
     * @param userDTO 新的用户信息
     * @return true 表示修改成功
     */
    boolean updateUser(Long userId, UserDTO userDTO);

    /**
     * 修改用户角色，并使该用户已签发的令牌失效。
     *
     * @param userId 用户 ID
     * @param role   新角色，不能为空
     * @return true 表示修改成功
     */
    Boolean changeUserRole(Long userId, UserRole role);

    /**
     * 停用用户（逻辑删除），并使该用户已签发的令牌失效。
     *
     * @param userId 用户 ID
     * @return true 表示停用成功
     */
    Boolean deleteUser(Long userId);
}