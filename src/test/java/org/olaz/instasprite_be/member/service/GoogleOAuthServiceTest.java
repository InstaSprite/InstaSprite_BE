package org.olaz.instasprite_be.member.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.verify;

import java.util.Optional;

import org.olaz.instasprite_be.member.exception.AccountLinkEmailNotVerifiedException;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.olaz.instasprite_be.member.dto.GoogleUserInfo;
import org.olaz.instasprite_be.member.dto.JwtDto;
import org.olaz.instasprite_be.member.entity.Member;
import org.olaz.instasprite_be.global.enums.MemberProvider;
import org.olaz.instasprite_be.member.exception.TotpInvalidCodeException;
import org.olaz.instasprite_be.member.exception.TotpRequiredException;
import org.olaz.instasprite_be.member.repository.MemberRepository;
import org.olaz.instasprite_be.global.util.JwtUtil;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
@DisplayName("GoogleOAuthService Unit Tests")
class GoogleOAuthServiceTest {

    @Mock private MemberRepository memberRepository;
    @Mock private JwtUtil jwtUtil;
    @Mock private TotpService totpService;
    @Mock private TokenStoreService tokenStoreService;

    @InjectMocks
    @Spy
    private GoogleOAuthService googleOAuthService;

    private GoogleUserInfo createGoogleUserInfo() {
        return GoogleUserInfo.builder()
                .googleId("12345")
                .email("test@gmail.com")
                .name("Test User")
                .pictureUrl("url")
                .emailVerified(true)
                .build();
    }

    private Member createGoogleMember() {
        Member member = Member.builder()
                .username("test")
                .name("Test User")
                .email("test@gmail.com")
                .googleId("12345")
                .provider(MemberProvider.GOOGLE)
                .build();
        ReflectionTestUtils.setField(member, "id", 1L);
        return member;
    }

    @Test
    @DisplayName("should login existing google user successfully")
    void loginWithGoogle_existingUser_success() {
        GoogleUserInfo userInfo = createGoogleUserInfo();
        doReturn(userInfo).when(googleOAuthService).verifyGoogleToken("valid-token");

        Member existingMember = createGoogleMember();
        existingMember.verifyEmail();
        
        given(memberRepository.findByGoogleId("12345")).willReturn(Optional.of(existingMember));

        JwtDto mockTokens = JwtDto.builder()
                .accessToken("access")
                .refreshToken("refresh")
                .build();
        given(jwtUtil.generateTokenDto(existingMember)).willReturn(mockTokens);

        JwtDto result = googleOAuthService.loginWithGoogle("valid-token", null);

        assertThat(result.getAccessToken()).isEqualTo("access");
        assertThat(result.getIsFirstTime()).isFalse();
        verify(tokenStoreService).saveRefreshToken(eq("1"), eq("refresh"), anyLong());
    }

    @Test
    @DisplayName("should create new user if google user does not exist")
    void loginWithGoogle_newUser_success() {
        GoogleUserInfo userInfo = createGoogleUserInfo();
        doReturn(userInfo).when(googleOAuthService).verifyGoogleToken("valid-token");

        given(memberRepository.findByGoogleId("12345")).willReturn(Optional.empty());
        given(memberRepository.findByEmail("test@gmail.com")).willReturn(Optional.empty());
        
        // Mock username generation logic (assuming username test does not exist)
        given(memberRepository.existsByUsername(anyString())).willReturn(false);

        Member savedMember = createGoogleMember();
        given(memberRepository.save(any(Member.class))).willReturn(savedMember);

        JwtDto mockTokens = JwtDto.builder()
                .accessToken("access")
                .refreshToken("refresh")
                .build();
        given(jwtUtil.generateTokenDto(savedMember)).willReturn(mockTokens);

        JwtDto result = googleOAuthService.loginWithGoogle("valid-token", null);

        assertThat(result.getAccessToken()).isEqualTo("access");
        assertThat(result.getIsFirstTime()).isTrue();
        verify(memberRepository).save(any(Member.class));
    }

    @Test
    @DisplayName("should throw TotpRequiredException if 2FA is enabled and code is missing")
    void loginWithGoogle_totpRequired_throws() {
        GoogleUserInfo userInfo = createGoogleUserInfo();
        doReturn(userInfo).when(googleOAuthService).verifyGoogleToken("valid-token");

        Member member = createGoogleMember();
        member.enableTotp();
        
        given(memberRepository.findByGoogleId("12345")).willReturn(Optional.of(member));

        assertThatThrownBy(() -> googleOAuthService.loginWithGoogle("valid-token", ""))
                .isInstanceOf(TotpRequiredException.class);
    }

    @Test
    @DisplayName("should throw TotpInvalidCodeException if 2FA code is wrong")
    void loginWithGoogle_totpInvalid_throws() {
        GoogleUserInfo userInfo = createGoogleUserInfo();
        doReturn(userInfo).when(googleOAuthService).verifyGoogleToken("valid-token");

        Member member = createGoogleMember();
        member.enableTotp();
        
        given(memberRepository.findByGoogleId("12345")).willReturn(Optional.of(member));
        given(totpService.verifyMemberCode(member, "000000")).willReturn(false);

        assertThatThrownBy(() -> googleOAuthService.loginWithGoogle("valid-token", "000000"))
                .isInstanceOf(TotpInvalidCodeException.class);
    }

    @Test
    @DisplayName("should automatically link Google to existing LOCAL account if email verified")
    void loginWithGoogle_linkLocal_success() {
        GoogleUserInfo userInfo = createGoogleUserInfo();
        doReturn(userInfo).when(googleOAuthService).verifyGoogleToken("valid-token");

        Member localMember = Member.builder()
                .username("test")
                .name("Test User")
                .email("test@gmail.com")
                .password("encoded_pass")
                .provider(MemberProvider.LOCAL)
                .build();
        ReflectionTestUtils.setField(localMember, "id", 1L);
        localMember.verifyEmail();

        given(memberRepository.findByGoogleId("12345")).willReturn(Optional.empty());
        given(memberRepository.findByEmail("test@gmail.com")).willReturn(Optional.of(localMember));

        given(memberRepository.save(any(Member.class))).willReturn(localMember);

        JwtDto mockTokens = JwtDto.builder()
                .accessToken("access")
                .refreshToken("refresh")
                .build();
        given(jwtUtil.generateTokenDto(localMember)).willReturn(mockTokens);

        JwtDto result = googleOAuthService.loginWithGoogle("valid-token", null);

        assertThat(result.getAccessToken()).isEqualTo("access");
        assertThat(result.getIsFirstTime()).isFalse();
        assertThat(localMember.getGoogleId()).isEqualTo("12345");
        assertThat(localMember.getProvider()).isEqualTo(MemberProvider.LINKED);
    }

    @Test
    @DisplayName("should throw AccountLinkEmailNotVerifiedException if linking to unverified LOCAL account")
    void loginWithGoogle_linkLocal_unverified_throws() {
        GoogleUserInfo userInfo = createGoogleUserInfo();
        doReturn(userInfo).when(googleOAuthService).verifyGoogleToken("valid-token");

        Member localMember = Member.builder()
                .username("test")
                .name("Test User")
                .email("test@gmail.com")
                .password("encoded_pass")
                .provider(MemberProvider.LOCAL)
                .build();
        // Do not verify email

        given(memberRepository.findByGoogleId("12345")).willReturn(Optional.empty());
        given(memberRepository.findByEmail("test@gmail.com")).willReturn(Optional.of(localMember));

        assertThatThrownBy(() -> googleOAuthService.loginWithGoogle("valid-token", null))
                .isInstanceOf(AccountLinkEmailNotVerifiedException.class);
    }
}
