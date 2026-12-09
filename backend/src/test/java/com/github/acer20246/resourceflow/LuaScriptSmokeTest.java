package com.github.acer20246.resourceflow;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest
@ActiveProfiles({"dev","test"})
class LuaScriptSmokeTest {

    @Autowired
    StringRedisTemplate redis;
    @Autowired @Qualifier("slotScript")
    DefaultRedisScript<Long> compareAndDelete;

    @Test
    void script_should_only_delete_value_owned_by_caller() {
        String key = "test:lua:compare-and-delete";
        List<String> keys = List.of(key);
        redis.delete(key);
        try {
            redis.opsForValue().set(key, "owner-a");

            assertEquals(0L, redis.execute(compareAndDelete, keys, "owner-b"));
            assertEquals("owner-a", redis.opsForValue().get(key));
            assertEquals(1L, redis.execute(compareAndDelete, keys, "owner-a"));
            assertEquals(0L, redis.execute(compareAndDelete, keys, "owner-a"));
        } finally {
            redis.delete(key);
        }
    }
}
