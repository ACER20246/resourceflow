package com.github.acer20246.resourceflow.mapper;

import com.github.acer20246.resourceflow.entity.User;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

/** 认证相关数据访问接口（{@code user} 表）。 */
@Mapper
public interface AuthMapper {

    /**
     * 新增用户记录。
     *
     * @param user 待新增的用户信息
     */
    void insert(User user);

    /**
     * 按登录用户名查询用户。
     *
     * @param username 登录用户名
     * @return 匹配的用户；不存在时返回 {@code null}
     */
    @Select("SELECT * FROM user WHERE username =#{username}")
    User getByUsername(String username);
}
