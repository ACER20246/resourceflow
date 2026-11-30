package com.github.acer20246.resourceflow.controller.admin;
import com.github.acer20246.resourceflow.common.enums.Status;
import com.github.acer20246.resourceflow.common.enums.UserRole;
import com.github.acer20246.resourceflow.common.result.PageResult;
import com.github.acer20246.resourceflow.dto.UserPageQueryDTO;
import com.github.acer20246.resourceflow.service.UserService;
import com.github.acer20246.resourceflow.vo.UserVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/users")
@Slf4j
@Tag(name = "管理员-用户接口", description = "管理员用户管理相关接口")
@RequiredArgsConstructor
public class AdminUserController {

    private final UserService userService;

    @Operation(summary = "分页查询用户")
    @GetMapping
    public PageResult<UserVO> listUsers(UserPageQueryDTO queryDTO) {
        log.info("查询用户, queryDTO: {}", queryDTO);
        return userService.listUsers(queryDTO);
    }

    @PatchMapping("/{userId}/role")
    @Operation(summary = "修改用户角色", description = "role 为 USER 或 ADMIN")
    public Boolean changeUserRole(@PathVariable Long userId, @RequestParam UserRole role) {
        log.info("修改用户角色, userId: {}, role: {}", userId, role);
        return userService.changeUserRole(userId, role);
    }

    @DeleteMapping("/{userId}")
    @Operation(summary = "删除用户")
    public Boolean deleteUser(@PathVariable Long userId) {
        log.info("删除用户, userId: {}", userId);
        return userService.deleteUser(userId);
    }

    @GetMapping("/{userId}")
    @Operation(summary = "根据用户id查询用户信息")
    public UserVO findByUserId(@PathVariable Long userId){
        log.info("查询用户信息, userId: {}", userId);
        return userService.findByUserId(userId);
    }

    @Operation(summary = "修改用户状态", description = "status 为 ENABLED 或 DISABLED")
    @PatchMapping("/{userId}/status")
    public Boolean changeUserStatus(@PathVariable Long userId, @RequestParam Status status) {
        log.info("修改用户状态, userId: {}, status: {}", userId, status);
        userService.changeUserStatus(userId, status);
        return true;
    }
}