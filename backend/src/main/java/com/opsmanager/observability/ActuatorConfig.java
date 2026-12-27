package com.opsmanager.observability;

import io.micrometer.core.instrument.binder.system.StaticMemoryMeterBinder;
import io.micrometer.core.instrument.binder.system.SystemMetrics;
import org.springframework.boot.actuate.health.*;
import org.springframework.boot.actuate.metrics.*;
import org.springframework.context.annotation.*;
import org.springframework.core.env.Environment;

import java.util.*;

@Configuration
public class ActuatorConfig {

    @Bean
    public HealthIndicator metricsHealthIndicator(Metrics metrics) {
        return health -> {
            // Coleta métricas básicas do Micrometer
            Map<String, Object> details = new HashMap<>();
            details.put("memory", Runtime.getRuntime().totalMemory());
            details.put("cpu", "not directly available via Actuator Health");
            return Health.up().withDetails(details).build();
        };
    }

    @Bean
    public MeterRegistryCustomizer<MeterRegistry> metricsCustomizer(Environment env) {
        return registry -> {
            // Adiciona etiqueta de organização/ambiente às métricas
            String appName = env.getProperty("spring.application.name", "opsmanager");
            registry.config().commonTags("application", appName);

            // Memory binder
            new StaticMemoryMeterBinder().bindTo(registry);

            // System metrics (CPU, etc.)
            new SystemMetrics().bindTo(registry);
        };
    }

    @Bean
    public HealthIndicator redisHealthIndicator(redis.clients.jedis.JedisPool jedisPool) {
        return health -> {
            try {
                jedisPool.getResource().ping();
                return Health.up().withDetail("status", "connected").build();
            } catch (Exception e) {
                return Health.down().withDetail("error", e.getMessage()).build();
            }
        };
    }
}