package com.cdac.appointment.common;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.redis.connection.RedisConnection;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.stereotype.Service;

import javax.sql.DataSource;
import java.sql.Connection;
import java.util.LinkedHashMap;
import java.util.Map;

/** Checks PostgreSQL and (if configured) Redis for {@code GET /api/health}. */
@Service
public class DependencyStatusService {

    private final DataSource dataSource;
    private final ObjectProvider<RedisConnectionFactory> redis;

    public DependencyStatusService(DataSource dataSource, ObjectProvider<RedisConnectionFactory> redis) {
        this.dataSource = dataSource;
        this.redis = redis;
    }

    public Map<String, String> status() {
        Map<String, String> result = new LinkedHashMap<>();
        result.put("postgres", postgresStatus());
        RedisConnectionFactory factory = redis.getIfAvailable();
        if (factory != null) {
            result.put("redis", redisStatus(factory));
        }
        return result;
    }

    private String postgresStatus() {
        try (Connection connection = dataSource.getConnection()) {
            return connection.isValid(2) ? "up" : "down";
        } catch (Exception e) {
            return "down";
        }
    }

    private String redisStatus(RedisConnectionFactory factory) {
        try (RedisConnection connection = factory.getConnection()) {
            return "PONG".equalsIgnoreCase(connection.ping()) ? "up" : "down";
        } catch (Exception e) {
            return "down";
        }
    }
}
