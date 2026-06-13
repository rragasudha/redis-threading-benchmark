package com.rragasudha.redisthreading.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.data.redis.connection.RedisStandaloneConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.serializer.StringRedisSerializer;

/**
 * Two explicit Lettuce connection factories — one per Redis instance.
 * Spring autoconfiguration is intentionally bypassed so each factory
 * targets a distinct port. If autoconfiguration took over, both templates
 * would hit the same instance and the benchmark would be invalid.
 */
@Configuration
public class RedisConfig {

    @Value("${redis.single.host}")
    private String singleHost;

    @Value("${redis.single.port}")
    private int singlePort;

    @Value("${redis.multi.host}")
    private String multiHost;

    @Value("${redis.multi.port}")
    private int multiPort;

    // --- single-threaded Redis (I/O threading OFF, port 6379) ---

    @Primary
    @Bean(name = "singleThreadedFactory")
    public LettuceConnectionFactory singleThreadedFactory() {
        return new LettuceConnectionFactory(new RedisStandaloneConfiguration(singleHost, singlePort));
    }

    @Primary
    @Bean(name = "singleRedisTemplate")
    public RedisTemplate<String, String> singleRedisTemplate() {
        return buildTemplate(singleThreadedFactory());
    }

    // --- multi-threaded Redis (I/O threading ON, port 6380) ---

    @Bean(name = "multiThreadedFactory")
    public LettuceConnectionFactory multiThreadedFactory() {
        return new LettuceConnectionFactory(new RedisStandaloneConfiguration(multiHost, multiPort));
    }

    @Bean(name = "multiRedisTemplate")
    public RedisTemplate<String, String> multiRedisTemplate() {
        return buildTemplate(multiThreadedFactory());
    }

    private RedisTemplate<String, String> buildTemplate(LettuceConnectionFactory factory) {
        RedisTemplate<String, String> template = new RedisTemplate<>();
        template.setConnectionFactory(factory);
        StringRedisSerializer serializer = new StringRedisSerializer();
        template.setKeySerializer(serializer);
        template.setValueSerializer(serializer);
        return template;
    }
}
