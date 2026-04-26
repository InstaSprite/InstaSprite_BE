package org.olaz.instasprite_be.member.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.olaz.instasprite_be.member.entity.Member;
import org.olaz.instasprite_be.global.enums.MemberProvider;
import org.olaz.instasprite_be.global.util.totp.Base32;
import org.olaz.instasprite_be.global.util.totp.TotpSecretCrypto;
import org.springframework.test.util.ReflectionTestUtils;

import java.nio.ByteBuffer;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.time.Instant;

@ExtendWith(MockitoExtension.class)
@DisplayName("TotpService Unit Tests")
class TotpServiceTest {

    @Mock
    private TotpSecretCrypto totpSecretCrypto;

    private TotpService totpService;

    @BeforeEach
    void setup() {
        totpService = new TotpService(totpSecretCrypto, "TestIssuer");
    }

    private Member createMember() {
        Member member = Member.builder()
                .username("testuser")
                .provider(MemberProvider.LOCAL)
                .build();
        ReflectionTestUtils.setField(member, "id", 1L);
        return member;
    }

    // Helper to generate a valid TOTP code for testing
    private String generateValidCode(String secretBase32, long epochSeconds) throws Exception {
        byte[] key = Base32.decode(secretBase32);
        long timeStep = epochSeconds / 30;
        byte[] counter = ByteBuffer.allocate(8).putLong(timeStep).array();

        Mac mac = Mac.getInstance("HmacSHA1");
        mac.init(new SecretKeySpec(key, "HmacSHA1"));
        byte[] hmac = mac.doFinal(counter);

        int offset = hmac[hmac.length - 1] & 0x0f;
        int binary =
                ((hmac[offset] & 0x7f) << 24) |
                ((hmac[offset + 1] & 0xff) << 16) |
                ((hmac[offset + 2] & 0xff) << 8) |
                (hmac[offset + 3] & 0xff);

        int otp = binary % 1000000;
        return String.format("%06d", otp);
    }

    @Test
    @DisplayName("should successfully enroll member and generate secret")
    void enroll_success() {
        Member member = createMember();
        given(totpSecretCrypto.encryptForStorage(anyString())).willAnswer(i -> "encrypted-" + i.getArgument(0));

        TotpService.Enrollment enrollment = totpService.enroll(member);

        assertThat(enrollment.getIssuer()).isEqualTo("TestIssuer");
        assertThat(enrollment.getAccountName()).isEqualTo("testuser");
        assertThat(enrollment.getSecret()).isNotBlank();
        assertThat(enrollment.getOtpauthUri()).contains("TestIssuer%3Atestuser");

        assertThat(member.getTotpSecret()).isEqualTo("encrypted-" + enrollment.getSecret());
    }

    @Test
    @DisplayName("verifyMemberCode should return false if member has no secret")
    void verifyMemberCode_noSecret_returnsFalse() {
        Member member = createMember();
        boolean result = totpService.verifyMemberCode(member, "123456");
        assertThat(result).isFalse();
    }

    @Test
    @DisplayName("verifyMemberCode should return true for valid code")
    void verifyMemberCode_validCode_returnsTrue() throws Exception {
        Member member = createMember();
        member.setupTotpSecret("encrypted-secret");

        String rawSecret = "JBSWY3DPEHPK3PXP"; // Base32 valid secret
        given(totpSecretCrypto.decryptFromStorage("encrypted-secret")).willReturn(rawSecret);

        String validCode = generateValidCode(rawSecret, Instant.now().getEpochSecond());

        boolean result = totpService.verifyMemberCode(member, validCode);
        assertThat(result).isTrue();
    }

    @Test
    @DisplayName("verifyMemberCode should return false for invalid format")
    void verifyCode_invalidFormat_returnsFalse() {
        boolean result = TotpService.verifyCode("JBSWY3DPEHPK3PXP", "123", Instant.now().getEpochSecond(), 1);
        assertThat(result).isFalse();

        result = TotpService.verifyCode("JBSWY3DPEHPK3PXP", "abcdef", Instant.now().getEpochSecond(), 1);
        assertThat(result).isFalse();
    }

    @Test
    @DisplayName("verifyMemberCode should return false for wrong code")
    void verifyCode_wrongCode_returnsFalse() {
        boolean result = TotpService.verifyCode("JBSWY3DPEHPK3PXP", "000000", Instant.now().getEpochSecond(), 1);
        assertThat(result).isFalse();
    }
}
