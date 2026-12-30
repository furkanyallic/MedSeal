package com.medseal.health;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.amqp.core.AmqpAdmin;
import org.springframework.amqp.core.QueueInformation;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.data.redis.connection.RedisConnection;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/health")
@Profile("api")
@RequiredArgsConstructor
@Tag(name = "7. Observability & Distributed Health")
public class DistributedHealthController {

    private final JdbcTemplate jdbcTemplate;
    private final StringRedisTemplate redisTemplate;
    private final AmqpAdmin amqpAdmin;

    @Value("${medseal.instance-id:local}")
    private String instanceId;

    @Value("${medseal.messaging.queue}")
    private String ingestQueueName;

    @Value("${medseal.messaging.dlq}")
    private String dlqName;

    @GetMapping("/distributed")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Endpoint #18: Inspect live status of PostgreSQL, Redis, RabbitMQ, and DLQ depth (ADMIN)")
    public Map<String, Object> inspectClusterHealth() {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("timestamp", Instant.now());
        result.put("servedByInstance", instanceId);

        boolean pgUp = checkPostgres();
        boolean redisUp = checkRedis();
        QueueInformation ingestInfo = safeQueueInfo(ingestQueueName);
        QueueInformation dlqInfo = safeQueueInfo(dlqName);
        boolean rabbitUp = ingestInfo != null;

        result.put("overallStatus", (pgUp && redisUp && rabbitUp) ? "UP" : "DEGRADED");
        result.put("postgresql", pgUp ? "UP" : "DOWN");
        result.put("redis", redisUp ? "UP" : "DOWN");
        result.put("rabbitmq", rabbitUp ? "UP" : "DOWN");
        result.put("ingestQueueDepth", ingestInfo != null ? ingestInfo.getMessageCount() : -1);
        result.put("activeAuditWorkers", ingestInfo != null ? ingestInfo.getConsumerCount() : -1);
        result.put("deadLetterQueueDepth", dlqInfo != null ? dlqInfo.getMessageCount() : -1);
        return result;
    }

    private boolean checkPostgres() {
        try {
            Integer one = jdbcTemplate.queryForObject("SELECT 1", Integer.class);
            return one != null && one == 1;
        } catch (Exception e) {
            return false;
        }
    }

    private boolean checkRedis() {
        try {
            return Boolean.TRUE.equals(redisTemplate.execute((RedisConnection conn) -> "PONG".equalsIgnoreCase(conn.ping())));
        } catch (Exception e) {
            return false;
        }
    }

    private QueueInformation safeQueueInfo(String queue) {
        try {
            return amqpAdmin.getQueueInfo(queue);
        } catch (Exception e) {
            return null;
        }
    }
}
