package com.github.acer20246.resourceflow.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.acer20246.resourceflow.common.enums.ErrorCode;
import com.github.acer20246.resourceflow.common.enums.Status;
import com.github.acer20246.resourceflow.common.enums.UserRole;
import com.github.acer20246.resourceflow.common.exception.BusinessException;
import com.github.acer20246.resourceflow.common.result.PageResult;
import com.github.acer20246.resourceflow.dto.UserDTO;
import com.github.acer20246.resourceflow.dto.UserPageQueryDTO;
import com.github.acer20246.resourceflow.entity.User;
import com.github.acer20246.resourceflow.mapper.UserMapper;
import com.github.acer20246.resourceflow.service.UserService;
import com.github.acer20246.resourceflow.vo.UserVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/** 用户服务实现（禁用、改角色和停用均会递增 tokenVersion 使旧 JWT 失效）。 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {

    private final UserMapper userMapper;

    @Override
    public UserVO findByUserId(Long userId) {
        log.info("根据用户id查询用户信息: {}", userId);
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException(ErrorCode.USER_NOT_FOUND);
        }
        return convertToUserVO(user);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void changeUserStatus(Long userId, Status status) {
        log.info("修改用户状态: userId={}, status={}", userId, status);
        if (status == null) {
            throw new BusinessException("用户状态不能为空", ErrorCode.BAD_REQUEST);
        }
        if (status == Status.DISABLED) {
            checkAdminSafe(userId, false);
        }
        User user = new User();
        user.setUserId(userId);
        user.setStatus(status);
        if (status == Status.DISABLED) {
            userMapper.bumpTokenVersion(userId);
        }
        user.setUpdatedAt(LocalDateTime.now());
        int rows = userMapper.updateById(user);
        if(rows==0){
            throw new BusinessException(ErrorCode.USER_NOT_FOUND);
        }
        log.info("用户状态修改成功: userId={}, status={}", userId, status);
    }

    @Override
    public PageResult<UserVO> listUsers(UserPageQueryDTO queryDTO) {
        log.info("分页查询用户: {}", queryDTO);
        long pageNum = queryDTO.getPage() == null || queryDTO.getPage() < 1 ? 1 : queryDTO.getPage();
        long pageSize = queryDTO.getPageSize() == null || queryDTO.getPageSize() < 1 ? 10 : queryDTO.getPageSize();
        Page<User> page = new Page<>(pageNum, pageSize);
        LambdaQueryWrapper<User> wrapper = new LambdaQueryWrapper<>();
        wrapper.like(queryDTO.getUsername() != null && !queryDTO.getUsername().isBlank(), User::getUsername, queryDTO.getUsername())
                .eq(queryDTO.getStudentNumber() != null && !queryDTO.getStudentNumber().isBlank(), User::getStudentNumber, queryDTO.getStudentNumber())
                .eq(queryDTO.getStatus() != null, User::getStatus, queryDTO.getStatus());
        userMapper.selectPage(page, wrapper);
        List<UserVO> records = page.getRecords().stream()
                .map(this::convertToUserVO)
                .collect(Collectors.toList());
        return new PageResult<>(records, page.getCurrent(), page.getSize(), page.getTotal());
    }

    private UserVO convertToUserVO(User user) {
        UserVO userVO = new UserVO();
        BeanUtils.copyProperties(user, userVO);
        userVO.setStatus(user.getStatus() == null ? null : user.getStatus());
        return userVO;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateUser(Long userId, UserDTO userDTO) {
        log.info("修改用户信息: userId={}", userId);
        User user = new User();
        user.setUserId(userId);
        if (userDTO != null) {
            user.setEmail(trimToNull(userDTO.getEmail()));
            user.setPhone(trimToNull(userDTO.getPhone()));
        }
        user.setUpdatedAt(LocalDateTime.now());
        try {
            int rows = userMapper.updateById(user);
            if (rows == 0) {
                throw new BusinessException(ErrorCode.USER_NOT_FOUND);
            }
            return true;
        } catch (DuplicateKeyException e) {
            throw new BusinessException("手机号或邮箱已被使用", ErrorCode.AUTH_USERNAME_EXISTS, e);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean changeUserRole(Long userId, UserRole role) {
        log.info("修改用户角色: userId={}, role={}", userId, role);
        if (role == null) {
            throw new BusinessException("用户角色不能为空", ErrorCode.BAD_REQUEST);
        }
        if (role != UserRole.ADMIN) {
            checkAdminSafe(userId, false);
        }
        User user = new User();
        user.setUserId(userId);
        user.setRole(role);
        user.setUpdatedAt(LocalDateTime.now());
        userMapper.bumpTokenVersion(userId);
        int rows = userMapper.updateById(user);
        if(rows==0){
            throw new BusinessException(ErrorCode.USER_NOT_FOUND);
        }
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean deleteUser(Long userId) {
        log.info("停用用户（逻辑删除）: {}", userId);
        checkAdminSafe(userId, true);
        User user = new User();
        user.setUserId(userId);
        user.setStatus(Status.DISABLED);
        user.setUpdatedAt(LocalDateTime.now());
        int rows = userMapper.updateById(user);
        if (rows == 0) {
            throw new BusinessException(ErrorCode.USER_NOT_FOUND);
        }
        userMapper.bumpTokenVersion(userId);
        return true;
    }

    private void checkAdminSafe(Long targetUserId, boolean allowNormalSelf) {
        Long currentUserId = currentUserIdOrNull();
        if (!allowNormalSelf && Objects.equals(currentUserId, targetUserId)) {
            throw new BusinessException("不能禁用或降级当前登录的管理员账号", ErrorCode.BAD_REQUEST);
        }
        User target = userMapper.selectById(targetUserId);
        if (target != null && target.getRole() == UserRole.ADMIN && target.getStatus() == Status.ENABLED) {
            if (Objects.equals(currentUserId, targetUserId)) {
                throw new BusinessException("不能注销或停用当前登录的管理员账号", ErrorCode.BAD_REQUEST);
            }
            long adminCount = userMapper.selectCount(new LambdaQueryWrapper<User>()
                    .eq(User::getRole, UserRole.ADMIN)
                    .eq(User::getStatus, Status.ENABLED));
            if (adminCount <= 1) {
                throw new BusinessException("系统至少需保留一名可用管理员", ErrorCode.BAD_REQUEST);
            }
        }
    }

    private static Long currentUserIdOrNull() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return (auth != null && auth.getPrincipal() instanceof Long id) ? id : null;
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

}
