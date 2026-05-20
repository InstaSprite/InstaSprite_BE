package org.olaz.instasprite_be.member.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.never;

import java.util.Optional;
import java.util.Set;

import org.springframework.test.util.ReflectionTestUtils;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import org.olaz.instasprite_be.member.dto.JwtDto;
import org.olaz.instasprite_be.member.dto.LocalLoginRequest;
import org.olaz.instasprite_be.member.dto.LocalRegisterRequest;
import org.olaz.instasprite_be.member.entity.Member;
import org.olaz.instasprite_be.global.enums.MemberProvider;
import org.olaz.instasprite_be.member.exception.EmailAlreadyRegisteredException;
import org.olaz.instasprite_be.member.exception.GoogleOnlyNoPasswordException;
import org.olaz.instasprite_be.member.exception.InvalidCredentialsException;
import org.olaz.instasprite_be.member.exception.ProviderMismatchException;
import org.olaz.instasprite_be.member.exception.TotpInvalidCodeException;
import org.olaz.instasprite_be.member.exception.TotpRequiredException;
import org.olaz.instasprite_be.member.exception.UsernameAlreadyExistException;
import org.olaz.instasprite_be.member.repository.MemberRepository;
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
    @Mock private TokenStoreService tokenStoreService;

    private static Validator validator;

    @BeforeAll
    static void setupValidator() {
        ValidatorFactory factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    private Member createLocalMember() {
        Member member = Member.builder()
                .username("testuser")
                .name("Test User")
                .email("test@example.com")
                .password("encodedPassword")
                .provider(MemberProvider.LOCAL)
                .build();
        ReflectionTestUtils.setField(member, "id", 1L);
        return member;
    }

    private Member createTotpEnabledMember() {
        Member member = createLocalMember();
        member.enableTotp();
        return member;
    }

    // ── Registration ──────────────────────────────────────────

    @Nested
    @DisplayName("Registration")
    class Register {

        @Test
        @DisplayName("should register successfully with valid data")
        void register_success() {
            LocalRegisterRequest request = new LocalRegisterRequest(
                    "newuser", "New User", "new@example.com", "Password1");

            given(memberRepository.existsByUsername("newuser")).willReturn(false);
            given(memberRepository.existsByEmail("new@example.com")).willReturn(false);
            given(passwordEncoder.encode("Password1")).willReturn("encodedPw");
            given(memberRepository.save(any(Member.class))).willAnswer(i -> i.getArgument(0));

            localAuthService.register(request);

            verify(memberRepository).save(any(Member.class));
            verify(passwordEncoder).encode("Password1");
        }

        @Test
        @DisplayName("should send verification email after successful registration")
        void register_sendsVerificationEmail() {
            LocalRegisterRequest request = new LocalRegisterRequest(
                    "newuser", "New User", "new@example.com", "Password1");

            given(memberRepository.existsByUsername("newuser")).willReturn(false);
            given(memberRepository.existsByEmail("new@example.com")).willReturn(false);
            given(passwordEncoder.encode("Password1")).willReturn("encodedPw");
            given(memberRepository.save(any(Member.class))).willAnswer(i -> i.getArgument(0));

            localAuthService.register(request);

            verify(emailVerificationService).sendVerificationEmailForLocalMember(any(Member.class));
        }

        @Test
        @DisplayName("should throw when username already exists")
        void register_duplicateUsername_throws() {
            LocalRegisterRequest request = new LocalRegisterRequest(
                    "existing", "User", "new@example.com", "Password1");

            given(memberRepository.existsByUsername("existing")).willReturn(true);

            assertThatThrownBy(() -> localAuthService.register(request))
                    .isInstanceOf(UsernameAlreadyExistException.class);

            verify(memberRepository, never()).save(any());
        }

        @Test
        @DisplayName("should throw when email already registered")
        void register_duplicateEmail_throws() {
            LocalRegisterRequest request = new LocalRegisterRequest(
                    "newuser", "User", "existing@example.com", "Password1");

            given(memberRepository.existsByUsername("newuser")).willReturn(false);
            given(memberRepository.existsByEmail("existing@example.com")).willReturn(true);

            assertThatThrownBy(() -> localAuthService.register(request))
                    .isInstanceOf(EmailAlreadyRegisteredException.class);

            verify(memberRepository, never()).save(any());
        }
    }

    // ── Login ─────────────────────────────────────────────────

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

            assertThat(result.getAccessToken()).isEqualTo("access-token");
            assertThat(result.getUsername()).isEqualTo("testuser");
        }

        @Test
        @DisplayName("should fall back to email lookup when username not found")
        void login_byEmail_success() {
            Member member = createLocalMember();
            LocalLoginRequest request = new LocalLoginRequest("test@example.com", "password123", null);

            given(memberRepository.findByUsername("test@example.com")).willReturn(Optional.empty());
            given(memberRepository.findByEmail("test@example.com")).willReturn(Optional.of(member));
            given(passwordEncoder.matches("password123", "encodedPassword")).willReturn(true);
            given(jwtUtil.generateTokenDto(member)).willReturn(
                    JwtDto.builder()
                            .type("Bearer")
                            .accessToken("access-token")
                            .refreshToken("refresh-token")
                            .build()
            );

            JwtDto result = localAuthService.login(request);

            assertThat(result.getAccessToken()).isEqualTo("access-token");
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
        @DisplayName("should throw when Google-only user tries local login")
        void login_googleOnlyNoPassword_throws() {
            Member googleMember = Member.builder()
                    .username("googleuser")
                    .name("Google User")
                    .email("google@example.com")
                    .provider(MemberProvider.GOOGLE)
                    .build();
            ReflectionTestUtils.setField(googleMember, "id", 2L);

            LocalLoginRequest request = new LocalLoginRequest("googleuser", "pass", null);

            given(memberRepository.findByUsername("googleuser")).willReturn(Optional.of(googleMember));

            assertThatThrownBy(() -> localAuthService.login(request))
                    .isInstanceOf(GoogleOnlyNoPasswordException.class);
        }

        @Test
        @DisplayName("should login successfully for LINKED account")
        void login_linkedAccount_success() {
            Member linkedMember = Member.builder()
                    .username("testuser")
                    .name("Test User")
                    .email("test@example.com")
                    .password("encodedPassword")
                    .provider(MemberProvider.LINKED)
                    .build();
            ReflectionTestUtils.setField(linkedMember, "id", 3L);

            LocalLoginRequest request = new LocalLoginRequest("testuser", "password123", null);

            given(memberRepository.findByUsername("testuser")).willReturn(Optional.of(linkedMember));
            given(passwordEncoder.matches("password123", "encodedPassword")).willReturn(true);
            given(jwtUtil.generateTokenDto(linkedMember)).willReturn(
                    JwtDto.builder()
                            .type("Bearer")
                            .accessToken("access-token")
                            .refreshToken("refresh-token")
                            .build()
            );

            JwtDto result = localAuthService.login(request);

            assertThat(result.getAccessToken()).isEqualTo("access-token");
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

        @Test
        @DisplayName("should throw when member has null password")
        void login_nullPassword_throws() {
            Member member = Member.builder()
                    .username("nullpw")
                    .name("NullPw User")
                    .email("nullpw@example.com")
                    .password(null)
                    .provider(MemberProvider.LOCAL)
                    .build();
            ReflectionTestUtils.setField(member, "id", 3L);

            LocalLoginRequest request = new LocalLoginRequest("nullpw", "anypass", null);

            given(memberRepository.findByUsername("nullpw")).willReturn(Optional.of(member));

            assertThatThrownBy(() -> localAuthService.login(request))
                    .isInstanceOf(InvalidCredentialsException.class);
        }
    }

    // ── TOTP / 2FA ────────────────────────────────────────────

    @Nested
    @DisplayName("Login with TOTP 2FA")
    class LoginTotp {

        @Test
        @DisplayName("should throw TotpRequiredException when 2FA enabled but no OTP provided")
        void login_totpRequired_throws() {
            Member member = createTotpEnabledMember();
            LocalLoginRequest request = new LocalLoginRequest("testuser", "password123", null);

            given(memberRepository.findByUsername("testuser")).willReturn(Optional.of(member));
            given(passwordEncoder.matches("password123", "encodedPassword")).willReturn(true);

            assertThatThrownBy(() -> localAuthService.login(request))
                    .isInstanceOf(TotpRequiredException.class);
        }

        @Test
        @DisplayName("should throw TotpRequiredException when OTP code is blank")
        void login_totpBlankCode_throws() {
            Member member = createTotpEnabledMember();
            LocalLoginRequest request = new LocalLoginRequest("testuser", "password123", "   ");

            given(memberRepository.findByUsername("testuser")).willReturn(Optional.of(member));
            given(passwordEncoder.matches("password123", "encodedPassword")).willReturn(true);

            assertThatThrownBy(() -> localAuthService.login(request))
                    .isInstanceOf(TotpRequiredException.class);
        }

        @Test
        @DisplayName("should throw TotpInvalidCodeException when OTP code is wrong")
        void login_totpInvalidCode_throws() {
            Member member = createTotpEnabledMember();
            LocalLoginRequest request = new LocalLoginRequest("testuser", "password123", "000000");

            given(memberRepository.findByUsername("testuser")).willReturn(Optional.of(member));
            given(passwordEncoder.matches("password123", "encodedPassword")).willReturn(true);
            given(totpService.verifyMemberCode(member, "000000")).willReturn(false);

            assertThatThrownBy(() -> localAuthService.login(request))
                    .isInstanceOf(TotpInvalidCodeException.class);
        }

        @Test
        @DisplayName("should succeed when 2FA enabled and valid OTP provided")
        void login_totpValid_success() {
            Member member = createTotpEnabledMember();
            LocalLoginRequest request = new LocalLoginRequest("testuser", "password123", "123456");

            given(memberRepository.findByUsername("testuser")).willReturn(Optional.of(member));
            given(passwordEncoder.matches("password123", "encodedPassword")).willReturn(true);
            given(totpService.verifyMemberCode(member, "123456")).willReturn(true);
            given(jwtUtil.generateTokenDto(member)).willReturn(
                    JwtDto.builder()
                            .type("Bearer")
                            .accessToken("access-token")
                            .refreshToken("refresh-token")
                            .build()
            );

            JwtDto result = localAuthService.login(request);

            assertThat(result.getAccessToken()).isEqualTo("access-token");
        }
    }

    // ── Bean Validation (Password & Username) ─────────────────

    @Nested
    @DisplayName("Registration Request Validation")
    class RequestValidation {

        @ParameterizedTest
        @ValueSource(strings = {"password", "12345678", "abcdefgh", "ABCDEFGH", "abcd1234", "ABCD1234"})
        @DisplayName("should reject passwords missing complexity requirements")
        void password_missingComplexity_fails(String weakPassword) {
            LocalRegisterRequest request = new LocalRegisterRequest(
                    "validuser", "Name", "test@example.com", weakPassword);

            Set<ConstraintViolation<LocalRegisterRequest>> violations = validator.validate(request);

            assertThat(violations).anyMatch(v ->
                    v.getPropertyPath().toString().equals("password")
                            && v.getMessage().contains("uppercase"));
        }

        @Test
        @DisplayName("should accept password with uppercase + lowercase + digit")
        void password_validComplexity_passes() {
            LocalRegisterRequest request = new LocalRegisterRequest(
                    "validuser", "Name", "test@example.com", "Password1");

            Set<ConstraintViolation<LocalRegisterRequest>> violations = validator.validate(request);

            assertThat(violations).noneMatch(v ->
                    v.getPropertyPath().toString().equals("password"));
        }

        @ParameterizedTest
        @ValueSource(strings = {"ab", "a"})
        @DisplayName("should reject usernames shorter than 3 characters")
        void username_tooShort_fails(String shortName) {
            LocalRegisterRequest request = new LocalRegisterRequest(
                    shortName, "Name", "test@example.com", "Password1");

            Set<ConstraintViolation<LocalRegisterRequest>> violations = validator.validate(request);

            assertThat(violations).anyMatch(v ->
                    v.getPropertyPath().toString().equals("username"));
        }

        @ParameterizedTest
        @ValueSource(strings = {"user name", "user@name", "user.name", "user-name", "user!name"})
        @DisplayName("should reject usernames with invalid characters")
        void username_invalidChars_fails(String invalidName) {
            LocalRegisterRequest request = new LocalRegisterRequest(
                    invalidName, "Name", "test@example.com", "Password1");

            Set<ConstraintViolation<LocalRegisterRequest>> violations = validator.validate(request);

            assertThat(violations).anyMatch(v ->
                    v.getPropertyPath().toString().equals("username")
                            && v.getMessage().contains("letters, numbers, and underscores"));
        }

        @ParameterizedTest
        @ValueSource(strings = {"abc", "user_123", "PixelArtist", "test_user_99"})
        @DisplayName("should accept valid usernames")
        void username_valid_passes(String validName) {
            LocalRegisterRequest request = new LocalRegisterRequest(
                    validName, "Name", "test@example.com", "Password1");

            Set<ConstraintViolation<LocalRegisterRequest>> violations = validator.validate(request);

            assertThat(violations).noneMatch(v ->
                    v.getPropertyPath().toString().equals("username"));
        }
    }
}
