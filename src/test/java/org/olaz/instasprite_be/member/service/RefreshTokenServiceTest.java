package org.olaz.instasprite_be.member.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;

import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.olaz.instasprite_be.member.dto.JwtDto;
import org.olaz.instasprite_be.member.entity.Member;
import org.olaz.instasprite_be.global.enums.MemberProvider;
import org.olaz.instasprite_be.member.exception.ExpiredRefreshTokenException;
import org.olaz.instasprite_be.member.exception.JwtInvalidException;
import org.olaz.instasprite_be.member.repository.MemberRepository;
import org.olaz.instasprite_be.global.util.JwtUtil;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
@DisplayName("RefreshTokenService Unit Tests")
class RefreshTokenServiceTest {

    @InjectMocks
    private RefreshTokenService refreshTokenService;

    @Mock private JwtUtil jwtUtil;
    @Mock private MemberRepository memberRepository;
    @Mock private TokenStoreService tokenStoreService;

    private Member createMember() {
        Member member = Member.builder()
                .username("testuser")
                .name("Test")
                .email("test@example.com")
                .provider(MemberProvider.LOCAL)
                .build();
        ReflectionTestUtils.setField(member, "id", 1L);
        return member;
    }

    @Test
    @DisplayName("should refresh token successfully when valid and present in Redis")
    void refreshToken_success() {
        Member member = createMember();
        ReflectionTestUtils.setField(refreshTokenService, "refreshTokenValidity", 1000L);

        given(jwtUtil.isRefreshToken("old-refresh-token")).willReturn(true);
        given(jwtUtil.getMemberIdFromToken("old-refresh-token")).willReturn("1");
        given(memberRepository.findById(1L)).willReturn(Optional.of(member));
        
        // Token is in Redis
        given(tokenStoreService.isValidAndRemove("1", "old-refresh-token")).willReturn(true);

        JwtDto newTokens = JwtDto.builder()
                .accessToken("new-access")
                .refreshToken("new-refresh")
                .build();
        given(jwtUtil.generateTokenDto(member)).willReturn(newTokens);

        JwtDto result = refreshTokenService.refreshToken("old-refresh-token");

        assertThat(result.getAccessToken()).isEqualTo("new-access");
        assertThat(result.getRefreshToken()).isEqualTo("new-refresh");

        verify(tokenStoreService).saveRefreshToken("1", "new-refresh", 1000L);
    }

    @Test
    @DisplayName("should throw ExpiredRefreshTokenException when token signature is invalid")
    void refreshToken_invalidSignature_throws() {
        given(jwtUtil.isRefreshToken("bad-token")).willReturn(false);

        assertThatThrownBy(() -> refreshTokenService.refreshToken("bad-token"))
                .isInstanceOf(JwtInvalidException.class);
    }

    @Test
    @DisplayName("should trigger reuse detection and revoke all tokens when token missing from Redis")
    void refreshToken_reuseDetection_throws() {
        Member member = createMember();
        
        given(jwtUtil.isRefreshToken("stolen-token")).willReturn(true);
        given(jwtUtil.getMemberIdFromToken("stolen-token")).willReturn("1");
        given(memberRepository.findById(1L)).willReturn(Optional.of(member));
        
        // Token is NOT in Redis (Reuse Detection triggered)
        given(tokenStoreService.isValidAndRemove("1", "stolen-token")).willReturn(false);

        assertThatThrownBy(() -> refreshTokenService.refreshToken("stolen-token"))
                .isInstanceOf(ExpiredRefreshTokenException.class);

        verify(tokenStoreService).revokeAllUserTokens("1");
    }
}
