package com.github.acer20246.resourceflow.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.Locale;

@Component
@Slf4j
public class LoginRateLimiter {
    /** 限流窗口大小，单位为秒。*/
    private static final int WINDOW = 60;
    /** 用户登录尝试次数限制。*/
    private static final int USER_LIMIT = 5;
    /** IP 登录尝试次数限制。*/
    private static final int IP_LIMIT = 30;
    @Value("${resourceflow.rate-limit.enabled:true}")
    private boolean enabled;

    private final StringRedisTemplate redis;
    private final DefaultRedisScript<Long> rateLimitScript;

    public LoginRateLimiter(StringRedisTemplate redis, @Qualifier("rateLimitScript") DefaultRedisScript<Long> rateLimitScript) {
        this.redis = redis;
        this.rateLimitScript = rateLimitScript;
    }
    public boolean check(String ip, String username) {
        if (!enabled) {
            return true;
        }
        try{
            Long ipCount = incr("login:ip:" + ip);
            if(ipCount != null&&ipCount > IP_LIMIT) {
                return false;
            }
            String user = username == null ? "" : username.trim().toLowerCase(Locale.ROOT);
            Long userCount = incr("login:user:" + user + ":ip:" + ip);
            return userCount == null || userCount <= USER_LIMIT;
        } catch (Exception e) {
            log.warn("登录限流 Redis 异常，降级放行: {}", e.getMessage());
            return true;
        }
    }
    private Long incr(String key) {
        return redis.execute(rateLimitScript, Collections.singletonList(key), String.valueOf(WINDOW));
    }
}
