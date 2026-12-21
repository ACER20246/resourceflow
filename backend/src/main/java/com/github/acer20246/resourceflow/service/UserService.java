package com.github.acer20246.resourceflow.service;

import com.github.acer20246.resourceflow.common.enums.Status;
import com.github.acer20246.resourceflow.common.enums.UserRole;
import com.github.acer20246.resourceflow.common.result.PageResult;
import com.github.acer20246.resourceflow.dto.UserDTO;
import com.github.acer20246.resourceflow.dto.UserPageQueryDTO;
import com.github.acer20246.resourceflow.vo.UserVO;

/**
 * 用户服务，提供用户资料查询、维护、角色调整与账号启停能力。
 *
 * <p>禁用账号、调整角色或逻辑停用账号时会递增 {@code tokenVersion}，使该用户此前签发的 JWT 失效。
 * 对管理员的禁用和降级操作带有保护，避免当前管理员误操作自身或系统失去最后一名可用管理员。</p>
 */
public interface UserService {

    /**
     * 按用户 ID 查询用户信息。
     *
     * @param userId 用户 ID
     * @return 不包含密码等敏感字段的用户视图
     * @throws com.github.acer20246.resourceflow.common.exception.BusinessException
     *         当用户不存在时抛出
     */
    UserVO findByUserId(Long userId);

    /**
     * 修改用户状态。
     *
     * <p>禁用时递增令牌版本，使旧 JWT 失效；禁用当前登录管理员或最后一名可用管理员会被拒绝。</p>
     *
     * @param userId 目标用户 ID
     * @param status 目标状态，{@code ENABLED} 表示启用，{@code DISABLED} 表示禁用
     * @throws com.github.acer20246.resourceflow.common.exception.BusinessException
     *         当状态为空、用户不存在或违反管理员保护规则时抛出
     */
    void changeUserStatus(Long userId, Status status);

    /**
     * 按用户名、学号和状态分页查询用户。
     *
     * @param queryDTO 分页及筛选条件
     * @return 用户视图分页结果
     */
    PageResult<UserVO> listUsers(UserPageQueryDTO queryDTO);

    /**
     * 修改用户可维护的基础资料，目前包括邮箱和手机号。
     *
     * <p>邮箱和手机号去除首尾空白后保存；空白字符串按 {@code null} 处理。</p>
     *
     * @param userId 用户 ID
     * @param userDTO 待更新的用户资料，传 {@code null} 时仅刷新更新时间
     * @return 更新成功返回 {@code true}
     * @throws com.github.acer20246.resourceflow.common.exception.BusinessException
     *         当用户不存在或邮箱、手机号已被其他用户使用时抛出
     */
    boolean updateUser(Long userId, UserDTO userDTO);

    /**
     * 修改用户角色并递增令牌版本，使旧 JWT 失效。
     *
     * <p>将用户调整为非管理员角色时执行管理员保护校验。</p>
     *
     * @param userId 目标用户 ID
     * @param role 目标角色，{@code USER} 或 {@code ADMIN}
     * @return 修改成功返回 {@code true}
     */
    Boolean changeUserRole(Long userId, UserRole role);

    /**
     * 逻辑停用用户并递增令牌版本，使旧 JWT 失效。
     *
     * @param userId 目标用户 ID
     * @return 停用成功返回 {@code true}
     * @throws com.github.acer20246.resourceflow.common.exception.BusinessException
     *         当用户不存在或违反管理员保护规则时抛出
     */
    Boolean deleteUser(Long userId);
}
