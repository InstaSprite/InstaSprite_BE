package org.olaz.instasprite_be.member.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.time.LocalDateTime;
import java.util.Optional;

import jakarta.mail.internet.MimeMessage;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.olaz.instasprite_be.member.dto.ResetPasswordRequest;
import org.olaz.instasprite_be.member.entity.Member;
import org.olaz.instasprite_be.global.enums.MemberProvider;
import org.olaz.instasprite_be.member.entity.PasswordResetToken;
import org.olaz.instasprite_be.member.exception.EmailNotVerifiedException;
import org.olaz.instasprite_be.member.exception.PasswordResetTokenExpiredException;
import org.olaz.instasprite_be.member.exception.PasswordResetTokenInvalidException;
import org.olaz.instasprite_be.member.exception.PasswordSameAsOldException;
import org.olaz.instasprite_be.member.exception.ProviderMismatchException;
import org.olaz.instasprite_be.member.repository.MemberRepository;
import org.olaz.instasprite_be.member.repository.PasswordResetTokenRepository;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
@DisplayName("PasswordResetService Unit Tests")
class PasswordResetServiceTest {

    @Mock private PasswordResetTokenRepository tokenRepository;
    @Mock private MemberRepository memberRepository;
    @Mock private JavaMailSender mailSender;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private MimeMessage mimeMessage;

    @InjectMocks
    private PasswordResetService passwordResetService;

    @BeforeEach
    void setup() {
        ReflectionTestUtils.setField(passwordResetService, "ttlMinutes", 30L);
        ReflectionTestUtils.setField(passwordResetService, "from", "no-reply@test.com");
    }

    private Member createMember(MemberProvider provider, boolean emailVerified) {
        Member member = Member.builder()
                .username("test")
                .name("Test User")
                .email("test@example.com")
                .provider(provider)
                .password("old-encoded")
                .build();
        ReflectionTestUtils.setField(member, "id", 1L);
        if (emailVerified) {
            member.verifyEmail();
        }
        return member;
    }

    @Test
    @DisplayName("should skip email if member is null")
    void sendPasswordResetEmail_nullMember_skips() {
        given(memberRepository.findByEmail("non@existent.com")).willReturn(Optional.empty());
        passwordResetService.sendPasswordResetEmail("non@existent.com");
        verify(mailSender, never()).createMimeMessage();
    }

    @Test
    @DisplayName("should throw ProviderMismatchException if Google user tries to reset")
    void sendPasswordResetEmail_googleUser_throws() {
        Member member = createMember(MemberProvider.GOOGLE, true);
        given(memberRepository.findByEmail("test@example.com")).willReturn(Optional.of(member));

        assertThatThrownBy(() -> passwordResetService.sendPasswordResetEmail("test@example.com"))
                .isInstanceOf(ProviderMismatchException.class);
    }

    @Test
    @DisplayName("should throw EmailNotVerifiedException if LOCAL user email not verified")
    void sendPasswordResetEmail_unverifiedLocalUser_throws() {
        Member member = createMember(MemberProvider.LOCAL, false);
        given(memberRepository.findByEmail("test@example.com")).willReturn(Optional.of(member));

        assertThatThrownBy(() -> passwordResetService.sendPasswordResetEmail("test@example.com"))
                .isInstanceOf(EmailNotVerifiedException.class);
    }

    @Test
    @DisplayName("should send reset email successfully for valid local user")
    void sendPasswordResetEmail_success() {
        Member member = createMember(MemberProvider.LOCAL, true);
        given(memberRepository.findByEmail("test@example.com")).willReturn(Optional.of(member));
        given(memberRepository.findByIdForUpdate(1L)).willReturn(Optional.of(member));
        given(mailSender.createMimeMessage()).willReturn(mimeMessage);

        passwordResetService.sendPasswordResetEmail("test@example.com");

        verify(tokenRepository).deleteAllUnusedByMemberId(1L);
        verify(tokenRepository).save(any(PasswordResetToken.class));
        verify(mailSender).send(mimeMessage);
    }

    @Test
    @DisplayName("should successfully reset password")
    void resetPassword_success() {
        Member member = createMember(MemberProvider.LOCAL, true);
        PasswordResetToken tokenEntity = new PasswordResetToken(member, "fake-hash", LocalDateTime.now().plusMinutes(10));

        given(tokenRepository.findByTokenHash(any(String.class))).willReturn(Optional.of(tokenEntity));
        given(passwordEncoder.matches("newPass123!", "old-encoded")).willReturn(false);
        given(passwordEncoder.encode("newPass123!")).willReturn("new-encoded");

        ResetPasswordRequest request = new ResetPasswordRequest("temp-token-string", "newPass123!");
        passwordResetService.resetPassword(request);

        assertThat(member.getPassword()).isEqualTo("new-encoded");
        assertThat(tokenEntity.isUsed()).isTrue();
    }

    @Test
    @DisplayName("should throw PasswordSameAsOldException if new password matches old")
    void resetPassword_samePassword_throws() {
        Member member = createMember(MemberProvider.LOCAL, true);
        PasswordResetToken tokenEntity = new PasswordResetToken(member, "fake-hash", LocalDateTime.now().plusMinutes(10));

        given(tokenRepository.findByTokenHash(any(String.class))).willReturn(Optional.of(tokenEntity));
        given(passwordEncoder.matches("old-pass", "old-encoded")).willReturn(true);

        ResetPasswordRequest request = new ResetPasswordRequest("temp-token-string", "old-pass");

        assertThatThrownBy(() -> passwordResetService.resetPassword(request))
                .isInstanceOf(PasswordSameAsOldException.class);
    }

    @Test
    @DisplayName("should throw PasswordResetTokenExpiredException if token is expired")
    void resetPassword_expiredToken_throws() {
        Member member = createMember(MemberProvider.LOCAL, true);
        PasswordResetToken tokenEntity = new PasswordResetToken(member, "fake-hash", LocalDateTime.now().minusMinutes(10));

        given(tokenRepository.findByTokenHash(any(String.class))).willReturn(Optional.of(tokenEntity));

        ResetPasswordRequest request = new ResetPasswordRequest("temp-token-string", "newPass123!");

        assertThatThrownBy(() -> passwordResetService.resetPassword(request))
                .isInstanceOf(PasswordResetTokenExpiredException.class);
    }
}
