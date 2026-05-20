package org.olaz.instasprite_be.member.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.never;

import java.util.Optional;
import java.time.LocalDateTime;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.olaz.instasprite_be.member.entity.Member;
import org.olaz.instasprite_be.member.entity.RefreshToken;
import org.olaz.instasprite_be.member.repository.MemberRepository;
import org.olaz.instasprite_be.member.repository.RefreshTokenRepository;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
@DisplayName("TokenStoreService Unit Tests")
class TokenStoreServiceTest {

    @InjectMocks
    private TokenStoreService tokenStoreService;

    @Mock
    private RefreshTokenRepository refreshTokenRepository;

    @Mock
    private MemberRepository memberRepository;

    private Member createMember() {
        Member member = Member.builder().build();
        ReflectionTestUtils.setField(member, "id", 1L);
        return member;
    }

    @Test
    @DisplayName("should save refresh token to PostgreSQL")
    void saveRefreshToken_success() {
        Member member = createMember();
        given(memberRepository.findById(1L)).willReturn(Optional.of(member));

        tokenStoreService.saveRefreshToken("1", "test-token", 1000L);

        verify(refreshTokenRepository).save(any(RefreshToken.class));
    }

    @Test
    @DisplayName("should return true if token was valid and removed")
    void isValidAndRemove_tokenExists_returnsTrue() {
        Member member = createMember();
        RefreshToken token = RefreshToken.builder()
                .member(member)
                .expiresAt(LocalDateTime.now().plusDays(1))
                .build();
        
        given(refreshTokenRepository.findByTokenHash(any(String.class))).willReturn(Optional.of(token));

        boolean result = tokenStoreService.isValidAndRemove("1", "valid-token");

        assertThat(result).isTrue();
        verify(refreshTokenRepository).delete(token);
    }

    @Test
    @DisplayName("should return false if token was not found")
    void isValidAndRemove_tokenMissing_returnsFalse() {
        given(refreshTokenRepository.findByTokenHash(any(String.class))).willReturn(Optional.empty());

        boolean result = tokenStoreService.isValidAndRemove("1", "invalid-token");

        assertThat(result).isFalse();
    }

    @Test
    @DisplayName("should explicitly revoke a single token for logout")
    void revokeToken_success() {
        tokenStoreService.revokeToken("1", "logout-token");

        verify(refreshTokenRepository).deleteByTokenHash(any(String.class));
    }

    @Test
    @DisplayName("should revoke all user tokens when reuse is detected")
    void revokeAllUserTokens_keysFound_deletesAll() {
        tokenStoreService.revokeAllUserTokens("1");

        verify(refreshTokenRepository).deleteAllByMemberId(1L);
    }
}
