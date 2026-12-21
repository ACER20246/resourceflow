package com.github.acer20246.resourceflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.github.acer20246.resourceflow.entity.User;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

/** 用户数据访问接口（{@code user} 表）。 */
@Mapper
public interface UserMapper extends BaseMapper<User> {
    /**
     * 排他锁定用户行（FOR UPDATE），串行化同一用户的并发预约。
     *
     * @param userId 用户 ID
     * @return 锁定的用户；不存在时返回 {@code null}
     */
    @Select("SELECT * FROM user WHERE user_id =#{userId} FOR UPDATE")
    User lockById(Long userId);

    /**
     * 原子递增令牌版本，使该用户此前签发的 JWT 失效。
     *
     * @param userId 用户 ID
     * @return 受影响的数据库行数
     */
    @Update("UPDATE user SET token_version = token_version + 1 WHERE user_id =#{userId}")
    int bumpTokenVersion(Long userId);
}
