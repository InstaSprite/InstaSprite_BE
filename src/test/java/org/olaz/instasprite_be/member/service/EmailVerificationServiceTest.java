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
import org.olaz.instasprite_be.member.entity.EmailVerificationToken;
import org.olaz.instasprite_be.member.entity.Member;
import org.olaz.instasprite_be.global.enums.MemberProvider;
import org.olaz.instasprite_be.member.exception.EmailVerifyTokenExpiredException;
import org.olaz.instasprite_be.member.exception.EmailVerifyTokenInvalidException;
import org.olaz.instasprite_be.global.error.exception.EmailSendFailException;
import org.olaz.instasprite_be.member.repository.EmailVerificationTokenRepository;
import org.olaz.instasprite_be.member.repository.MemberRepository;
import org.olaz.instasprite_be.global.event.EmailVerifiedEvent;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
@DisplayName("EmailVerificationService Unit Tests")
class EmailVerificationServiceTest {

    @Mock private EmailVerificationTokenRepository tokenRepository;
    @Mock private MemberRepository memberRepository;
    @Mock private JavaMailSender mailSender;
    @Mock private ApplicationEventPublisher applicationEventPublisher;
    @Mock private MimeMessage mimeMessage;

    @InjectMocks
    private EmailVerificationService emailVerificationService;

    @BeforeEach
    void setup() {
        ReflectionTestUtils.setField(emailVerificationService, "ttlMinutes", 30L);
        ReflectionTestUtils.setField(emailVerificationService, "from", "no-reply@test.com");
        ReflectionTestUtils.setField(emailVerificationService, "self", emailVerificationService);
    }

    private Member createMember(MemberProvider provider, boolean emailVerified) {
        Member member = Member.builder()
                .username("test")
                .name("Test User")
                .email("test@example.com")
                .provider(provider)
                .build();
        ReflectionTestUtils.setField(member, "id", 1L);
        if (emailVerified) {
            member.verifyEmail();
        }
        return member;
    }

    @Test
    @DisplayName("should skip sending email if provider is not LOCAL")
    void sendVerificationEmailForLocalMember_notLocal_skips() {
        Member member = createMember(MemberProvider.GOOGLE, false);
        emailVerificationService.sendVerificationEmailForLocalMember(member);
        verify(memberRepository, never()).findByIdForUpdate(anyLong());
    }

    @Test
    @DisplayName("should skip sending email if already verified")
    void sendVerificationEmailForLocalMember_alreadyVerified_skips() {
        Member member = createMember(MemberProvider.LOCAL, true);
        emailVerificationService.sendVerificationEmailForLocalMember(member);
        verify(memberRepository, never()).findByIdForUpdate(anyLong());
    }

    @Test
    @DisplayName("should send verification email successfully")
    void sendVerificationEmailForLocalMember_success() {
        Member member = createMember(MemberProvider.LOCAL, false);

        given(memberRepository.findByIdForUpdate(1L)).willReturn(Optional.of(member));
        given(mailSender.createMimeMessage()).willReturn(mimeMessage);

        emailVerificationService.sendVerificationEmailForLocalMember(member);

        verify(tokenRepository).deleteAllUnusedByMemberId(1L);
        verify(tokenRepository).save(any(EmailVerificationToken.class));
        verify(mailSender).send(mimeMessage);
    }

    @Test
    @DisplayName("should not throw if JavaMailSender fails, allowing registration to proceed")
    void sendVerificationEmailForLocalMember_mailSenderFails_throws() {
        Member member = createMember(MemberProvider.LOCAL, false);

        given(memberRepository.findByIdForUpdate(1L)).willReturn(Optional.of(member));
        given(mailSender.createMimeMessage()).willThrow(new RuntimeException("Mail server down"));

        // Since it's @Async and catches exceptions, it shouldn't throw
        org.junit.jupiter.api.Assertions.assertDoesNotThrow(() ->
            emailVerificationService.sendVerificationEmailForLocalMember(member)
        );
    }

    @Test
    @DisplayName("should issue a new token and invalidate old ones")
    void issueToken_success() {
        Member member = createMember(MemberProvider.LOCAL, false);
        given(memberRepository.findByIdForUpdate(1L)).willReturn(Optional.of(member));

        EmailVerificationService.IssueResult result = emailVerificationService.issueToken(1L);

        assertThat(result.getRawToken()).isNotEmpty();
        assertThat(result.getExpiresAt()).isNotNull();
        verify(tokenRepository).deleteAllUnusedByMemberId(1L);
        verify(tokenRepository).save(any(EmailVerificationToken.class));
    }

    @Test
    @DisplayName("should throw if token is missing or blank")
    void verifyByToken_blankToken_throws() {
        assertThatThrownBy(() -> emailVerificationService.verifyByToken(""))
                .isInstanceOf(EmailVerifyTokenInvalidException.class);
    }

    @Test
    @DisplayName("should successfully verify email and publish event")
    void verifyByToken_success() {
        Member member = createMember(MemberProvider.LOCAL, false);
        EmailVerificationToken tokenEntity = new EmailVerificationToken(member, "fake-hash", LocalDateTime.now().plusMinutes(10));
        
        // Use reflection to mock findByTokenHash since it hashes the raw string internally
        // Instead of testing the hash algo exactly, we pass the raw string and assume it hits our mock.
        // But since verifyByToken hashes the input, we must intercept whatever it searches for.
        given(tokenRepository.findByTokenHash(any(String.class))).willReturn(Optional.of(tokenEntity));

        emailVerificationService.verifyByToken("raw-token-string");

        assertThat(member.isEmailVerified()).isTrue();
        assertThat(tokenEntity.isUsed()).isTrue();
        verify(applicationEventPublisher).publishEvent(any(EmailVerifiedEvent.class));
    }

    @Test
    @DisplayName("should throw expired exception if token is past expiry")
    void verifyByToken_expired_throws() {
        Member member = createMember(MemberProvider.LOCAL, false);
        EmailVerificationToken tokenEntity = new EmailVerificationToken(member, "fake-hash", LocalDateTime.now().minusMinutes(10));

        given(tokenRepository.findByTokenHash(any(String.class))).willReturn(Optional.of(tokenEntity));

        assertThatThrownBy(() -> emailVerificationService.verifyByToken("raw-token-string"))
                .isInstanceOf(EmailVerifyTokenExpiredException.class);
    }
}
