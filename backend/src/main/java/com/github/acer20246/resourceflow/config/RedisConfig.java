package com.github.acer20246.resourceflow.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.script.DefaultRedisScript;

/**
 * Redis 配置：提供预约相关 Lua 脚本的 Bean。
 */
@Configuration
public class RedisConfig {

    /**
     * 加载时段抢占锁的比较并删除 Lua 脚本。
     *
     * @return 返回受影响行数的 Redis 脚本 Bean
     */
    @Bean
    public DefaultRedisScript<Long> slotScript() {
        DefaultRedisScript<Long> redisScript = new DefaultRedisScript<>();
        redisScript.setLocation(new ClassPathResource("lua/slot.lua"));
        redisScript.setResultType(Long.class);
        return redisScript;
    }

    /**
     * 加载预约准入 Lua 脚本，用于原子完成幂等判定、满员拦截与抢占占位。
     *
     * @return 返回准入状态字符串的 Redis 脚本 Bean
     */
    @Bean
    public DefaultRedisScript<String> reservationEnterScript() {
        DefaultRedisScript<String> redisScript = new DefaultRedisScript<>();
        redisScript.setLocation(new ClassPathResource("lua/reservation_enter.lua"));
        redisScript.setResultType(String.class);
        return redisScript;
    }

    /**
     * 加载登录限流 Lua 脚本，用于原子递增计数并在窗口首次命中时设置过期时间。
     *
     * @return 返回当前窗口内累计请求次数的 Redis 脚本 Bean
     */
    @Bean
    public DefaultRedisScript<Long> rateLimitScript() {
        DefaultRedisScript<Long> redisScript = new DefaultRedisScript<>();
        redisScript.setLocation(new ClassPathResource("lua/rate_limit.lua"));
        redisScript.setResultType(Long.class);
        return redisScript;
    }
}
