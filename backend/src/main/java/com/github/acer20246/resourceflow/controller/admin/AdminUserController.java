package com.github.acer20246.resourceflow.controller.admin;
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
 * <p>基础路径 {@code /api/admin/users}，由安全配置限制为 ADMIN 角色，
 * 可查询用户、调整角色和状态以及删除用户；用户本人维护资料走
 * {@code UserController}。</p>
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
     * 分页查询用户。
     *
     * @param queryDTO 分页与过滤条件
     * @return 用户分页结果
     */
    @Operation(summary = "分页查询用户")
    @GetMapping
    public PageResult<UserVO> listUsers(@Valid UserPageQueryDTO queryDTO) {
        log.info("查询用户, queryDTO: {}", queryDTO);
        return userService.listUsers(queryDTO);
    }

    /**
     * 修改指定用户的角色。
     *
     * @param userId 用户 ID
     * @param role   目标角色，取值 USER 或 ADMIN
     * @return 修改是否成功
     */
    @PatchMapping("/{userId}/role")
    @Operation(summary = "修改用户角色", description = "role 为 USER 或 ADMIN")
    public Boolean changeUserRole(
            @PathVariable @Positive(message = "用户 ID 必须为正数") Long userId,
            @RequestParam UserRole role) {
        log.info("修改用户角色, userId: {}, role: {}", userId, role);
        return userService.changeUserRole(userId, role);
    }

    /**
     * 删除指定用户。
     *
     * @param userId 用户 ID
     * @return 删除是否成功
     */
    @DeleteMapping("/{userId}")
    @Operation(summary = "删除用户")
    public Boolean deleteUser(@PathVariable @Positive(message = "用户 ID 必须为正数") Long userId) {
        log.info("删除用户, userId: {}", userId);
        return userService.deleteUser(userId);
    }

    /**
     * 查询指定用户的信息。
     *
     * @param userId 用户 ID
     * @return 用户信息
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
     * @param userId 用户 ID
     * @param status 目标状态，取值 ENABLED 或 DISABLED
     * @return 固定返回 true，表示状态已提交修改
     */
    @Operation(summary = "修改用户状态", description = "status 为 ENABLED 或 DISABLED")
    @PatchMapping("/{userId}/status")
    public Boolean changeUserStatus(
            @PathVariable @Positive(message = "用户 ID 必须为正数") Long userId,
            @RequestParam Status status) {
        log.info("修改用户状态, userId: {}, status: {}", userId, status);
        userService.changeUserStatus(userId, status);
        return true;
    }
}