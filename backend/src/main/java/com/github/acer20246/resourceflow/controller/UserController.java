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
 * <p>基础路径 {@code /api/users/me}，用户 ID 从登录令牌中获取，
 * 因此只能查询、修改或注销自己的账号，无法操作其他用户。</p>
 */
@RestController
@Slf4j
@Tag(name = "用户管理", description = "用户管理相关接口")
@RequestMapping("/api/users/me")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;

    /**
     * 查询当前登录用户的信息。
     *
     * @param userId 当前登录用户 ID，由框架从令牌注入
     * @return 用户信息
     */
    @GetMapping
    @Operation(summary = "根据用户id查询用户信息")
    public UserVO findByUserId(@AuthenticationPrincipal Long userId){
        log.info("查询用户信息, userId: {}", userId);
        return userService.findByUserId(userId);
    }

    /**
     * 修改当前登录用户的资料。
     *
     * @param userId  当前登录用户 ID，由框架从令牌注入
     * @param userDTO 待修改的字段
     * @return 修改是否成功
     */
    @PatchMapping
    @Operation(summary = "修改用户信息")
    public Boolean updateUser(@AuthenticationPrincipal Long userId, @Valid @RequestBody UserDTO userDTO) {
        log.info("修改用户信息, user: {}", userDTO);
        return userService.updateUser(userId, userDTO);
    }

    /**
     * 注销当前登录用户的账号。
     *
     * @param userId 当前登录用户 ID，由框架从令牌注入
     * @return 删除是否成功
     */
    @DeleteMapping
    @Operation(summary = "删除用户")
    public Boolean deleteUser(@AuthenticationPrincipal Long userId) {
        log.info("删除用户, userId: {}", userId);
        return userService.deleteUser(userId);
    }
}
