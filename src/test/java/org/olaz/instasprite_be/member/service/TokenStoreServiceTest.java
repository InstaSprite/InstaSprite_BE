package org.olaz.instasprite_be.member.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.never;

import java.time.Duration;
import java.util.Set;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.olaz.instasprite_be.global.util.CacheKey;

@ExtendWith(MockitoExtension.class)
@DisplayName("TokenStoreService Unit Tests")
class TokenStoreServiceTest {

    @InjectMocks
    private TokenStoreService tokenStoreService;

    @Mock
    private RedisTemplate<String, Object> redisTemplate;

    @Mock
    private ValueOperations<String, Object> valueOperations;

    @Test
    @DisplayName("should save refresh token to Redis with correct key and TTL")
    void saveRefreshToken_success() {
        given(redisTemplate.opsForValue()).willReturn(valueOperations);

        tokenStoreService.saveRefreshToken("1", "test-token", 1000L);

        verify(valueOperations).set(
                eq(CacheKey.REFRESH_TOKEN_PREFIX + "1:test-token"),
                eq("active"),
                eq(Duration.ofMillis(1000L))
        );
    }

    @Test
    @DisplayName("should return true if token was valid and removed")
    void isValidAndRemove_tokenExists_returnsTrue() {
        given(redisTemplate.delete(CacheKey.REFRESH_TOKEN_PREFIX + "1:valid-token")).willReturn(true);

        boolean result = tokenStoreService.isValidAndRemove("1", "valid-token");

        assertThat(result).isTrue();
        verify(redisTemplate).delete(CacheKey.REFRESH_TOKEN_PREFIX + "1:valid-token");
    }

    @Test
    @DisplayName("should return false if token was not found in Redis")
    void isValidAndRemove_tokenMissing_returnsFalse() {
        given(redisTemplate.delete(CacheKey.REFRESH_TOKEN_PREFIX + "1:invalid-token")).willReturn(false);

        boolean result = tokenStoreService.isValidAndRemove("1", "invalid-token");

        assertThat(result).isFalse();
        verify(redisTemplate).delete(CacheKey.REFRESH_TOKEN_PREFIX + "1:invalid-token");
    }

    @Test
    @DisplayName("should explicitly revoke a single token for logout")
    void revokeToken_success() {
        tokenStoreService.revokeToken("1", "logout-token");

        verify(redisTemplate).delete(CacheKey.REFRESH_TOKEN_PREFIX + "1:logout-token");
    }

    @Test
    @DisplayName("should revoke all user tokens when reuse is detected")
    void revokeAllUserTokens_keysFound_deletesAll() {
        Set<String> keys = Set.of("RT:1:token1", "RT:1:token2");
        given(redisTemplate.keys(CacheKey.REFRESH_TOKEN_PREFIX + "1:*")).willReturn(keys);

        tokenStoreService.revokeAllUserTokens("1");

        verify(redisTemplate).delete(keys);
    }

    @Test
    @DisplayName("should do nothing if no tokens found when revoking all")
    void revokeAllUserTokens_noKeysFound_doesNothing() {
        given(redisTemplate.keys(CacheKey.REFRESH_TOKEN_PREFIX + "1:*")).willReturn(Set.of());

        tokenStoreService.revokeAllUserTokens("1");

        verify(redisTemplate, never()).delete(any(Set.class));
    }
}
