package com.github.acer20246.resourceflow.controller.admin;
import com.github.acer20246.resourceflow.common.annotation.AuditLog;
import com.github.acer20246.resourceflow.common.enums.Status;
import com.github.acer20246.resourceflow.common.enums.UserRole;
import com.github.acer20246.resourceflow.common.result.PageResult;
import com.github.acer20246.resourceflow.dto.UserPageQueryDTO;
import com.github.acer20246.resourceflow.service.UserService;
import com.github.acer20246.resourceflow.vo.UserVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * 管理员用户管理接口。
 *
 * <p>提供 {@code /api/admin/users} 下的用户分页查询、详情查看、角色调整、启停用与逻辑停用能力。
 * 禁用、降级和停用操作会保护当前管理员及系统最后一个可用管理员。</p>
 */
@Validated
@RestController
@RequestMapping("/api/admin/users")
@Slf4j
@Tag(name = "管理员-用户接口", description = "管理员用户管理相关接口")
@RequiredArgsConstructor
public class AdminUserController {

    private final UserService userService;

    /**
     * 按用户名、学号和状态分页查询用户。
     *
     * @param queryDTO 分页参数与可选筛选条件
     * @return 用户资料分页结果
     */
    @Operation(summary = "分页查询用户")
    @GetMapping
    public PageResult<UserVO> listUsers(@Valid UserPageQueryDTO queryDTO) {
        log.info("查询用户, queryDTO: {}", queryDTO);
        return userService.listUsers(queryDTO);
    }

    /**
     * 修改指定用户角色，并使用户此前签发的 JWT 失效。
     *
     * @param userId 用户 ID，必须为正数
     * @param role 目标角色，{@code USER} 或 {@code ADMIN}
     * @return 修改成功返回 {@code true}
     */
    @PatchMapping("/{userId}/role")
    @Operation(summary = "修改用户角色", description = "role 为 USER 或 ADMIN")
    @AuditLog(module = "USER", operation = "CHANGE_ROLE", targetType = "USER", targetId = "#userId")
    public Boolean changeUserRole(
            @PathVariable @Positive(message = "用户 ID 必须为正数") Long userId,
            @RequestParam UserRole role) {
        log.info("修改用户角色, userId: {}, role: {}", userId, role);
        return userService.changeUserRole(userId, role);
    }

    /**
     * 逻辑停用指定用户，并使该用户此前签发的 JWT 失效。
     *
     * @param userId 用户 ID，必须为正数
     * @return 停用成功返回 {@code true}
     */
    @DeleteMapping("/{userId}")
    @Operation(summary = "删除用户")
    @AuditLog(module = "USER", operation = "DELETE", targetType = "USER", targetId = "#userId")
    public Boolean deleteUser(@PathVariable @Positive(message = "用户 ID 必须为正数") Long userId) {
        log.info("删除用户, userId: {}", userId);
        return userService.deleteUser(userId);
    }

    /**
     * 查询指定用户的资料。
     *
     * @param userId 用户 ID，必须为正数
     * @return 用户资料视图
     */
    @GetMapping("/{userId}")
    @Operation(summary = "根据用户id查询用户信息")
    public UserVO findByUserId(@PathVariable @Positive(message = "用户 ID 必须为正数") Long userId){
        log.info("查询用户信息, userId: {}", userId);
        return userService.findByUserId(userId);
    }

    /**
     * 修改指定用户的启用状态。
     *
     * <p>禁用时使旧 JWT 失效，并执行当前管理员及最后一名可用管理员保护校验。</p>
     *
     * @param userId 用户 ID，必须为正数
     * @param status 目标状态，{@code ENABLED} 或 {@code DISABLED}
     * @return 修改成功返回 {@code true}
     */
    @Operation(summary = "修改用户状态", description = "status 为 ENABLED 或 DISABLED")
    @AuditLog(module = "USER", operation = "CHANGE_STATUS", targetType = "USER", targetId = "#userId")
    @PatchMapping("/{userId}/status")
    public Boolean changeUserStatus(
            @PathVariable @Positive(message = "用户 ID 必须为正数") Long userId,
            @RequestParam Status status) {
        log.info("修改用户状态, userId: {}, status: {}", userId, status);
        userService.changeUserStatus(userId, status);
        return true;
    }
}