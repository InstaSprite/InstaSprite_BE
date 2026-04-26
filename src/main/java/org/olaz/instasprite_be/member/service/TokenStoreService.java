package org.olaz.instasprite_be.member.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.olaz.instasprite_be.global.util.CacheKey;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Set;

/**
 * Service for managing JWT refresh tokens in Redis.
 * Supports token rotation and reuse detection.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TokenStoreService {

    private final RedisTemplate<String, Object> redisTemplate;

    /**
     * Store a refresh token in Redis mapped to the member ID.
     */
    public void saveRefreshToken(String memberId, String refreshToken, long expiryInMillis) {
        String key = buildKey(memberId, refreshToken);
        redisTemplate.opsForValue().set(key, "active", Duration.ofMillis(expiryInMillis));
        log.info("Saved refresh token for member: {}", memberId);
    }

    /**
     * Validates a refresh token and immediately removes it to enforce rotation.
     * Returns true if the token existed (was valid).
     */
    public boolean isValidAndRemove(String memberId, String refreshToken) {
        String key = buildKey(memberId, refreshToken);
        Boolean deleted = redisTemplate.delete(key);
        return Boolean.TRUE.equals(deleted);
    }

    /**
     * Revokes a specific refresh token (used for logout).
     */
    public void revokeToken(String memberId, String refreshToken) {
        String key = buildKey(memberId, refreshToken);
        redisTemplate.delete(key);
        log.info("Revoked specific refresh token for member: {}", memberId);
    }

    /**
     * Revokes all refresh tokens for a user (used for reuse detection / full logout).
     */
    public void revokeAllUserTokens(String memberId) {
        String pattern = CacheKey.REFRESH_TOKEN_PREFIX + memberId + ":*";
        Set<String> keys = redisTemplate.keys(pattern);
        if (keys != null && !keys.isEmpty()) {
            redisTemplate.delete(keys);
            log.warn("Revoked all {} refresh tokens for member: {}", keys.size(), memberId);
        }
    }

    private String buildKey(String memberId, String refreshToken) {
        // Key format: RT:{memberId}:{refreshToken}
        return CacheKey.REFRESH_TOKEN_PREFIX + memberId + ":" + refreshToken;
    }
}
