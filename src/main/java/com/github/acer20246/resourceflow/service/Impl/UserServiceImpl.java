package com.github.acer20246.resourceflow.service.Impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.acer20246.resourceflow.common.enums.ErrorCode;
import com.github.acer20246.resourceflow.common.enums.Status;
import com.github.acer20246.resourceflow.common.enums.UserRole;
import com.github.acer20246.resourceflow.common.exception.BusinessException;
import com.github.acer20246.resourceflow.common.filter.JwtAuthenticationFilter;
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
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {

    private final UserMapper userMapper;
    private final StringRedisTemplate redis;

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
        evictAuthCacheAfterCommit(userId);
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
                .eq(queryDTO.getStudentNumber() != null && !queryDTO.getStudentNumber().isBlank(), User::getStudentNumber, queryDTO.getStudentNumber());
        userMapper.selectPage(page, wrapper);
        List<UserVO> records = page.getRecords().stream()
                .map(this::convertToUserVO)
                .collect(Collectors.toList());
        return new PageResult<>(records, page.getCurrent(), page.getSize(), page.getTotal());
    }

    private UserVO convertToUserVO(User user) {
        UserVO userVO = new UserVO();
        BeanUtils.copyProperties(user, userVO);
        userVO.setStatus(user.getStatus() == null ? null : user.getStatus().name());
        return userVO;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateUser(Long userId, UserDTO userDTO) {
        log.info("修改用户信息: userId={}", userId);
        User user = new User();
        BeanUtils.copyProperties(userDTO,user);
        user.setUserId(userId);
        user.setUpdatedAt(LocalDateTime.now());
        int rows = userMapper.updateById(user);
        if(rows==0){
            throw new BusinessException(ErrorCode.USER_NOT_FOUND);
        }
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean changeUserRole(Long userId, UserRole role) {
        log.info("修改用户角色: userId={}, role={}", userId, role);
        if (role == null) {
            throw new BusinessException("用户角色不能为空", ErrorCode.BAD_REQUEST);
        }
        User user = new User();
        user.setUserId(userId);
        user.setRole(role.name());
        userMapper.bumpTokenVersion(userId);
        int rows = userMapper.updateById(user);
        if(rows==0){
            throw new BusinessException(ErrorCode.USER_NOT_FOUND);
        }
        evictAuthCacheAfterCommit(userId);
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean deleteUser(Long userId) {
        log.info("停用用户（逻辑删除）: {}", userId);
        User user = new User();
        user.setUserId(userId);
        user.setStatus(Status.DISABLED);
        user.setUpdatedAt(LocalDateTime.now());
        int rows = userMapper.updateById(user);
        if (rows == 0) {
            throw new BusinessException(ErrorCode.USER_NOT_FOUND);
        }
        userMapper.bumpTokenVersion(userId);
        evictAuthCacheAfterCommit(userId);
        return true;
    }

    // 3. 新增私有方法（事务提交后再删缓存，兼容无事务单测，Redis 异常不影响主流程）
    private void evictAuthCacheAfterCommit(Long userId) {
        Runnable evict = () -> {
            try {
                redis.delete(JwtAuthenticationFilter.AUTH_CACHE_PREFIX + userId);
            } catch (RuntimeException e) {
                log.warn("清理用户鉴权缓存失败: userId={}, error={}", userId, e.toString());
            }
        };
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    evict.run();
                }
            });
        } else {
            evict.run();
        }
    }
}
