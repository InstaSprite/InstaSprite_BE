package org.olaz.instasprite_be.domain.member.service;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.never;

import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import org.olaz.instasprite_be.domain.member.dto.JwtDto;
import org.olaz.instasprite_be.domain.member.dto.LocalLoginRequest;
import org.olaz.instasprite_be.domain.member.dto.LocalRegisterRequest;
import org.olaz.instasprite_be.domain.member.entity.Member;
import org.olaz.instasprite_be.global.enums.MemberProvider;
import org.olaz.instasprite_be.domain.member.exception.EmailAlreadyRegisteredException;
import org.olaz.instasprite_be.domain.member.exception.InvalidCredentialsException;
import org.olaz.instasprite_be.domain.member.exception.ProviderMismatchException;
import org.olaz.instasprite_be.domain.member.exception.UsernameAlreadyExistException;
import org.olaz.instasprite_be.domain.member.repository.MemberRepository;
import org.olaz.instasprite_be.global.util.JwtUtil;

@ExtendWith(MockitoExtension.class)
@DisplayName("LocalAuthService Unit Tests")
class LocalAuthServiceTest {

    @InjectMocks
    private LocalAuthService localAuthService;

    @Mock private MemberRepository memberRepository;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private JwtUtil jwtUtil;
    @Mock private TotpService totpService;
    @Mock private EmailVerificationService emailVerificationService;

    private Member createLocalMember() {
        return Member.builder()
                .username("testuser")
                .name("Test User")
                .email("test@example.com")
                .password("encodedPassword")
                .provider(MemberProvider.LOCAL)
                .build();
    }

    @Nested
    @DisplayName("Registration")
    class Register {

        @Test
        @DisplayName("should register successfully with valid data")
        void register_success() {
            // given
            LocalRegisterRequest request = new LocalRegisterRequest(
                    "newuser", "New User", "new@example.com", "password123");

            given(memberRepository.existsByUsername("newuser")).willReturn(false);
            given(memberRepository.existsByEmail("new@example.com")).willReturn(false);
            given(passwordEncoder.encode("password123")).willReturn("encodedPw");
            given(memberRepository.save(any(Member.class))).willAnswer(i -> i.getArgument(0));

            // when
            localAuthService.register(request);

            // then
            verify(memberRepository).save(any(Member.class));
            verify(passwordEncoder).encode("password123");
        }

        @Test
        @DisplayName("should throw when username already exists")
        void register_duplicateUsername_throws() {
            LocalRegisterRequest request = new LocalRegisterRequest(
                    "existing", "User", "new@example.com", "pass");

            given(memberRepository.existsByUsername("existing")).willReturn(true);

            assertThatThrownBy(() -> localAuthService.register(request))
                    .isInstanceOf(UsernameAlreadyExistException.class);

            verify(memberRepository, never()).save(any());
        }

        @Test
        @DisplayName("should throw when email already registered")
        void register_duplicateEmail_throws() {
            LocalRegisterRequest request = new LocalRegisterRequest(
                    "newuser", "User", "existing@example.com", "pass");

            given(memberRepository.existsByUsername("newuser")).willReturn(false);
            given(memberRepository.existsByEmail("existing@example.com")).willReturn(true);

            assertThatThrownBy(() -> localAuthService.register(request))
                    .isInstanceOf(EmailAlreadyRegisteredException.class);

            verify(memberRepository, never()).save(any());
        }
    }

    @Nested
    @DisplayName("Login")
    class Login {

        @Test
        @DisplayName("should return JWT on valid credentials")
        void login_success() {
            Member member = createLocalMember();
            LocalLoginRequest request = new LocalLoginRequest("testuser", "password123", null);

            given(memberRepository.findByUsername("testuser")).willReturn(Optional.of(member));
            given(passwordEncoder.matches("password123", "encodedPassword")).willReturn(true);
            given(jwtUtil.generateTokenDto(member)).willReturn(
                    JwtDto.builder()
                            .type("Bearer")
                            .accessToken("access-token")
                            .refreshToken("refresh-token")
                            .name("Test User")
                            .username("testuser")
                            .email("test@example.com")
                            .build()
            );

            JwtDto result = localAuthService.login(request);

            assert result.getAccessToken().equals("access-token");
            assert result.getUsername().equals("testuser");
        }

        @Test
        @DisplayName("should throw on wrong password")
        void login_wrongPassword_throws() {
            Member member = createLocalMember();
            LocalLoginRequest request = new LocalLoginRequest("testuser", "wrongpassword", null);

            given(memberRepository.findByUsername("testuser")).willReturn(Optional.of(member));
            given(passwordEncoder.matches("wrongpassword", "encodedPassword")).willReturn(false);

            assertThatThrownBy(() -> localAuthService.login(request))
                    .isInstanceOf(InvalidCredentialsException.class);
        }

        @Test
        @DisplayName("should throw when Google user tries local login")
        void login_providerMismatch_throws() {
            Member googleMember = Member.builder()
                    .username("googleuser")
                    .name("Google User")
                    .email("google@example.com")
                    .provider(MemberProvider.GOOGLE)
                    .build();

            LocalLoginRequest request = new LocalLoginRequest("googleuser", "pass", null);

            given(memberRepository.findByUsername("googleuser")).willReturn(Optional.of(googleMember));

            assertThatThrownBy(() -> localAuthService.login(request))
                    .isInstanceOf(ProviderMismatchException.class);
        }

        @Test
        @DisplayName("should throw when user not found")
        void login_userNotFound_throws() {
            LocalLoginRequest request = new LocalLoginRequest("unknown", "pass", null);

            given(memberRepository.findByUsername("unknown")).willReturn(Optional.empty());
            given(memberRepository.findByEmail("unknown")).willReturn(Optional.empty());

            assertThatThrownBy(() -> localAuthService.login(request))
                    .isInstanceOf(InvalidCredentialsException.class);
        }
    }
}
