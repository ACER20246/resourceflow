package com.github.acer20246.resourceflow.service;

import com.github.acer20246.resourceflow.common.enums.Status;
import com.github.acer20246.resourceflow.common.enums.UserRole;
import com.github.acer20246.resourceflow.common.result.PageResult;
import com.github.acer20246.resourceflow.dto.UserDTO;
import com.github.acer20246.resourceflow.dto.UserPageQueryDTO;
import com.github.acer20246.resourceflow.vo.UserVO;

public interface UserService {
    UserVO findByUserId(Long userId);

    void changeUserStatus(Long userId, Status status);

    PageResult<UserVO> listUsers(UserPageQueryDTO queryDTO);

    boolean updateUser(Long userId, UserDTO userDTO);

    Boolean changeUserRole(Long userId, UserRole role);

    Boolean deleteUser(Long userId);
}
