package org.olaz.instasprite_be.member.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;

import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.olaz.instasprite_be.member.entity.Member;
import org.olaz.instasprite_be.global.enums.MemberProvider;
import org.olaz.instasprite_be.member.exception.MemberDoesNotExistException;
import org.olaz.instasprite_be.member.exception.TotpAlreadyEnabledException;
import org.olaz.instasprite_be.member.exception.TotpInvalidCodeException;
import org.olaz.instasprite_be.member.exception.TotpNotEnabledException;
import org.olaz.instasprite_be.member.exception.TotpNotEnrolledException;
import org.olaz.instasprite_be.member.repository.MemberRepository;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
@DisplayName("MemberTwoFactorService Unit Tests")
class MemberTwoFactorServiceTest {

    @Mock private MemberRepository memberRepository;
    @Mock private TotpService totpService;

    @InjectMocks
    private MemberTwoFactorService memberTwoFactorService;

    private Member createMember() {
        Member member = Member.builder()
                .username("test")
                .provider(MemberProvider.LOCAL)
                .build();
        ReflectionTestUtils.setField(member, "id", 1L);
        return member;
    }

    @Test
    @DisplayName("isTotpEnabled should return correct status")
    void isTotpEnabled_success() {
        Member member = createMember();
        member.enableTotp();
        given(memberRepository.findById(1L)).willReturn(Optional.of(member));

        boolean result = memberTwoFactorService.isTotpEnabled(1L);

        assertThat(result).isTrue();
    }

    @Test
    @DisplayName("enrollTotp should throw if already enabled")
    void enrollTotp_alreadyEnabled_throws() {
        Member member = createMember();
        member.enableTotp();
        given(memberRepository.findById(1L)).willReturn(Optional.of(member));

        assertThatThrownBy(() -> memberTwoFactorService.enrollTotp(1L))
                .isInstanceOf(TotpAlreadyEnabledException.class);
    }

    @Test
    @DisplayName("enrollTotp should return enrollment details")
    void enrollTotp_success() {
        Member member = createMember();
        TotpService.Enrollment mockEnrollment = TotpService.Enrollment.builder()
                .secret("base32-secret")
                .build();

        given(memberRepository.findById(1L)).willReturn(Optional.of(member));
        given(totpService.enroll(member)).willReturn(mockEnrollment);

        TotpService.Enrollment result = memberTwoFactorService.enrollTotp(1L);

        assertThat(result.getSecret()).isEqualTo("base32-secret");
        verify(memberRepository).save(member);
    }

    @Test
    @DisplayName("enableTotp should throw if not enrolled")
    void enableTotp_notEnrolled_throws() {
        Member member = createMember(); // totpSecret is null
        given(memberRepository.findById(1L)).willReturn(Optional.of(member));

        assertThatThrownBy(() -> memberTwoFactorService.enableTotp(1L, "123456"))
                .isInstanceOf(TotpNotEnrolledException.class);
    }

    @Test
    @DisplayName("enableTotp should throw on invalid code")
    void enableTotp_invalidCode_throws() {
        Member member = createMember();
        member.setupTotpSecret("encrypted-secret");
        given(memberRepository.findById(1L)).willReturn(Optional.of(member));
        given(totpService.verifyMemberCode(member, "000000")).willReturn(false);

        assertThatThrownBy(() -> memberTwoFactorService.enableTotp(1L, "000000"))
                .isInstanceOf(TotpInvalidCodeException.class);
    }

    @Test
    @DisplayName("enableTotp should enable 2FA on valid code")
    void enableTotp_success() {
        Member member = createMember();
        member.setupTotpSecret("encrypted-secret");
        given(memberRepository.findById(1L)).willReturn(Optional.of(member));
        given(totpService.verifyMemberCode(member, "123456")).willReturn(true);

        memberTwoFactorService.enableTotp(1L, "123456");

        assertThat(member.isTotpEnabled()).isTrue();
        verify(memberRepository).save(member);
    }

    @Test
    @DisplayName("disableTotp should throw if not enabled")
    void disableTotp_notEnabled_throws() {
        Member member = createMember();
        given(memberRepository.findById(1L)).willReturn(Optional.of(member));

        assertThatThrownBy(() -> memberTwoFactorService.disableTotp(1L, "123456"))
                .isInstanceOf(TotpNotEnabledException.class);
    }

    @Test
    @DisplayName("disableTotp should throw on invalid code")
    void disableTotp_invalidCode_throws() {
        Member member = createMember();
        member.enableTotp();
        given(memberRepository.findById(1L)).willReturn(Optional.of(member));
        given(totpService.verifyMemberCode(member, "000000")).willReturn(false);

        assertThatThrownBy(() -> memberTwoFactorService.disableTotp(1L, "000000"))
                .isInstanceOf(TotpInvalidCodeException.class);
    }

    @Test
    @DisplayName("disableTotp should disable 2FA on valid code")
    void disableTotp_success() {
        Member member = createMember();
        member.enableTotp();
        given(memberRepository.findById(1L)).willReturn(Optional.of(member));
        given(totpService.verifyMemberCode(member, "123456")).willReturn(true);

        memberTwoFactorService.disableTotp(1L, "123456");

        assertThat(member.isTotpEnabled()).isFalse();
        verify(memberRepository).save(member);
    }
}
