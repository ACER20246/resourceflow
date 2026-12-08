package com.github.acer20246.resourceflow.vo;

import com.github.acer20246.resourceflow.common.enums.Status;
import com.github.acer20246.resourceflow.common.enums.UserRole;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserVO {
    private Long userId;
    private String studentNumber;
    private String username;
    private String phone;
    private String email;
    private UserRole role;
    private Status status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
