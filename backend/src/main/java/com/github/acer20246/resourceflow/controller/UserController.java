package com.github.acer20246.resourceflow.controller;
import com.github.acer20246.resourceflow.dto.UserDTO;
import com.github.acer20246.resourceflow.service.UserService;
import com.github.acer20246.resourceflow.vo.UserVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/**
 * 当前登录用户的个人资料接口（用户端）。
 *
 * <p>提供 {@code /api/users/me} 下的本人资料查询、联系方式修改与账号注销能力，操作对象由认证主体确定。</p>
 */
@RestController
@Slf4j
@Tag(name = "用户管理", description = "用户管理相关接口")
@RequestMapping("/api/users/me")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;

    /**
     * 查询当前登录用户的个人资料。
     *
     * @param userId 由认证上下文注入的当前用户 ID
     * @return 当前用户资料视图
     */
    @GetMapping
    @Operation(summary = "根据用户id查询用户信息")
    public UserVO findByUserId(@AuthenticationPrincipal Long userId){
        log.info("查询用户信息, userId: {}", userId);
        return userService.findByUserId(userId);
    }

    /**
     * 修改当前登录用户的邮箱和手机号等可维护资料。
     *
     * @param userId 由认证上下文注入的当前用户 ID
     * @param userDTO 待更新的用户资料
     * @return 更新成功返回 {@code true}
     */
    @PatchMapping
    @Operation(summary = "修改用户信息")
    public Boolean updateUser(@AuthenticationPrincipal Long userId, @Valid @RequestBody UserDTO userDTO) {
        log.info("修改用户信息, userId={}", userId);
        return userService.updateUser(userId, userDTO);
    }

    /**
     * 逻辑停用当前登录用户账号，并使该用户此前签发的 JWT 失效。
     *
     * @param userId 由认证上下文注入的当前用户 ID
     * @return 注销成功返回 {@code true}
     */
    @DeleteMapping
    @Operation(summary = "删除用户")
    public Boolean deleteUser(@AuthenticationPrincipal Long userId) {
        log.info("删除用户, userId: {}", userId);
        return userService.deleteUser(userId);
    }
}
