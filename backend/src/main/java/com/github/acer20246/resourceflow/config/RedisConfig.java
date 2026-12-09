package com.github.acer20246.resourceflow.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.data.redis.serializer.GenericJacksonJsonRedisSerializer;
import org.springframework.data.redis.serializer.StringRedisSerializer;
import tools.jackson.databind.json.JsonMapper;

/**
 * Redis 配置：提供 JSON 序列化的通用 RedisTemplate，以及预约相关 Lua 脚本的 Bean。
 */
@Slf4j
@Configuration
public class RedisConfig {

    /**
     * 创建 RedisTemplate，键使用字符串序列化，值使用 JSON 序列化。
     *
     * @param redisConnectionFactory Redis 连接工厂
     * @return 初始化完成的 RedisTemplate
     */
    @Bean
    public RedisTemplate<String, Object> redisTemplate(RedisConnectionFactory redisConnectionFactory) {
        log.info("开始创建redis模板对象");
        //创建RedisTemplate对象
        RedisTemplate<String, Object> redisTemplate = new RedisTemplate<>();
        redisTemplate.setConnectionFactory(redisConnectionFactory);
        //键使用字符串序列化，保证 key 可读
        StringRedisSerializer stringRedisSerializer = new StringRedisSerializer();
        redisTemplate.setKeySerializer(stringRedisSerializer);
        redisTemplate.setHashKeySerializer(stringRedisSerializer);
        //对象转换为json
        GenericJacksonJsonRedisSerializer jsonSerializer = new GenericJacksonJsonRedisSerializer(JsonMapper.builder().build());
        redisTemplate.setValueSerializer(jsonSerializer);
        redisTemplate.setHashValueSerializer(jsonSerializer);
        //校验并初始化模板
        redisTemplate.afterPropertiesSet();
        return redisTemplate;
    }

    /**
     * 加载时段名额相关的 Lua 脚本，脚本返回 Long 类型结果。
     *
     * @return 可复用的 Redis 脚本对象
     */
    @Bean
    public DefaultRedisScript<Long> slotScript() {
        DefaultRedisScript<Long> redisScript = new DefaultRedisScript<>();
        //设置lua脚本
        redisScript.setLocation(new ClassPathResource("lua/slot.lua"));
        //设置返回类型
        redisScript.setResultType(Long.class);
        return redisScript;
    }
}
