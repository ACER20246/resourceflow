package com.github.acer20246.resourceflow.mapper;

import com.github.acer20246.resourceflow.entity.User;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

/**
 * 认证相关数据访问接口，对应 {@code user} 表。
 *
 * <p>供注册和登录流程使用，只包含按用户名查询与新增用户两个操作。</p>
 */
@Mapper
public interface AuthMapper {
    /**
     * 新增用户。
     *
     * <p>仅写入用户名、密码、角色、状态、联系方式及时间字段，用户 ID 由数据库自增生成。</p>
     *
     * @param user 待新增的用户信息
     */
    void insert(User user);

    /**
     * 按登录用户名查询用户。
     *
     * @param username 登录用户名
     * @return 用户记录；用户名不存在时返回 null
     */
    @Select("SELECT * FROM user WHERE username =#{username}")
    User getByUsername(String username);
}
