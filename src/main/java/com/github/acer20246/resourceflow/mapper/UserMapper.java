package com.github.acer20246.resourceflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.github.acer20246.resourceflow.entity.User;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.Collection;

/**
 * 用户数据访问接口，对应 {@code user} 表。
 *
 * <p>登录用户信息、角色和账号状态均存放在该表；主要供需要行锁或令牌版本控制的场景使用，
 * 普通增删改查可继承 {@link BaseMapper} 的能力。</p>
 */
@Mapper
public interface UserMapper extends BaseMapper<User> {
    /**
     * 按用户 ID 查询并锁定用户行。
     *
     * <p>SQL 带 {@code FOR UPDATE}，需在事务中调用，用于串行化同一用户的并发预约等操作。</p>
     *
     * @param userId 用户 ID
     * @return 用户记录；用户不存在时返回 null
     */
    @Select("SELECT * FROM user WHERE user_id =#{userId} FOR UPDATE")
    User lockById(Long userId);

    /**
     * 递增用户的令牌版本，使已签发的 JWT 失效。
     *
     * <p>登出、禁用或角色变更时调用；JWT 中保存的 tokenVersion 与库中不一致时校验失败。
     * 原子自增，无需先加锁。</p>
     *
     * @param userId 用户 ID
     * @return 影响行数，0 表示用户不存在
     */
    @Update("UPDATE user SET token_version = token_version + 1 WHERE user_id =#{userId}")
    int bumpTokenVersion(Long userId);
}
