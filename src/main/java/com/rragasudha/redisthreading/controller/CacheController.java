package com.rragasudha.redisthreading.controller;

import com.rragasudha.redisthreading.service.CacheService;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/cache")
public class CacheController {

    private final CacheService cacheService;

    public CacheController(CacheService cacheService) {
        this.cacheService = cacheService;
    }

    @GetMapping(value = "/{key}", produces = MediaType.TEXT_PLAIN_VALUE)
    public ResponseEntity<String> get(
            @PathVariable String key,
            @RequestParam(defaultValue = "single") String mode) {
        String value = cacheService.get(key, mode);
        return value != null
                ? ResponseEntity.ok(value)
                : ResponseEntity.notFound().build();
    }

    @PostMapping(value = "/{key}", consumes = MediaType.TEXT_PLAIN_VALUE, produces = MediaType.TEXT_PLAIN_VALUE)
    public ResponseEntity<String> set(
            @PathVariable String key,
            @RequestParam(defaultValue = "single") String mode,
            @RequestBody String value) {
        cacheService.set(key, value, mode);
        return ResponseEntity.ok("OK");
    }
}
