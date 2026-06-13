package com.rragasudha.redisthreading.service;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

@Service
public class CacheService {

    private final RedisTemplate<String, String> singleRedisTemplate;
    private final RedisTemplate<String, String> multiRedisTemplate;

    public CacheService(
            @Qualifier("singleRedisTemplate") RedisTemplate<String, String> singleRedisTemplate,
            @Qualifier("multiRedisTemplate") RedisTemplate<String, String> multiRedisTemplate) {
        this.singleRedisTemplate = singleRedisTemplate;
        this.multiRedisTemplate = multiRedisTemplate;
    }

    public String get(String key, String mode) {
        return templateFor(mode).opsForValue().get(key);
    }

    public void set(String key, String value, String mode) {
        templateFor(mode).opsForValue().set(key, value);
    }

    private RedisTemplate<String, String> templateFor(String mode) {
        return "multi".equalsIgnoreCase(mode) ? multiRedisTemplate : singleRedisTemplate;
    }
}
