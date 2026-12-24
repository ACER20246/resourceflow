package com.github.acer20246.resourceflow.chaos;

import com.zaxxer.hikari.HikariDataSource;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * ChaosManager 统一管理混沌测试开关，避免在代码中硬编码字符串。
 *
 * <p>混沌测试开关的命名规则为 {@code <模块>_<场景>}，例如：</p>
 * <ul>
 *     <li>{@code SLOW_SQL}：模拟慢 SQL</li>
 *     <li>{@code POOL_EXHAUSTION}：模拟连接池耗尽</li>
 *     <li>{@code REDIS_TIMEOUT}：模拟 Redis 超时</li>
 *     <li>{@code OUTBOX_BACKLOG}：模拟 Outbox 堆积</li>
 *     <li>{@code AUTH_FAILURE}：模拟认证失败</li>
 * </ul>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ChaosManager {
    // 统一开关常量，避免埋点处拼错
    public static final String SLOW_SQL         = "SLOW_SQL";
    public static final String POOL_EXHAUSTION  = "POOL_EXHAUSTION";
    public static final String REDIS_TIMEOUT    = "REDIS_TIMEOUT";
    public static final String OUTBOX_BACKLOG   = "OUTBOX_BACKLOG";
    public static final String AUTH_FAILURE     = "AUTH_FAILURE";
    private final DataSource dataSource;
    private final List<Connection> heldConnections = new CopyOnWriteArrayList<>();
    private final Map<String, Boolean> chaosSwitches = new ConcurrentHashMap<>();

    /**
     * 查询指定混沌测试场景是否已开启。
     */
    public boolean isEnabled(String scenario) {
        return Boolean.TRUE.equals(chaosSwitches.get(normalize(scenario)));
    }

    public synchronized void enable(String scenario) {
        String key = normalize(scenario);
        chaosSwitches.put(key, true);
        if (POOL_EXHAUSTION.equals(key) && heldConnections.isEmpty()) {
            int maxPoolSize = (dataSource instanceof HikariDataSource hds)
                    ? hds.getMaximumPoolSize() : 2;
            try {
                // 动态读取 Hikari 连接池上限并全部占用
                for (int i = 0; i < maxPoolSize; i++) {
                    heldConnections.add(dataSource.getConnection());
                }
                log.warn("[CHAOS] 开启 POOL_EXHAUSTION: poolMaxSize={}, 已占用连接数={}",
                        maxPoolSize, heldConnections.size());
            } catch (SQLException e) {
                log.error("[CHAOS] 占用连接池失败: 已占用={}", heldConnections.size(), e);
            }
        } else {
            log.warn("[CHAOS] 开启故障场景: {}", key);
        }
    }

    public synchronized void disable(String scenario) {
        String key = normalize(scenario);
        chaosSwitches.put(key, false);
        if (POOL_EXHAUSTION.equals(key)) {
            releaseHeldConnections();
        }
        log.info("[CHAOS] 关闭故障场景: {}", key);
    }

    public synchronized void reset() {
        chaosSwitches.clear();
        releaseHeldConnections();
        log.info("[CHAOS] 已重置全部故障场景");
    }

    public Map<String, Boolean> status() {
        return Collections.unmodifiableMap(chaosSwitches);
    }

    private void releaseHeldConnections() {
        int count = heldConnections.size();
        for (Connection conn : heldConnections) {
            try {
                conn.close();
            } catch (SQLException e) {
                log.warn("[CHAOS] 释放占用连接失败", e);
            }
        }
        heldConnections.clear();
        if (count > 0) {
            log.info("[CHAOS] 已释放占用的数据库连接数: {}", count);
        }
    }

    private String normalize(String scenario) {
        return scenario == null ? "" : scenario.trim().toUpperCase(Locale.ROOT);
    }
}
