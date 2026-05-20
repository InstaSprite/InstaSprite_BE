package org.olaz.instasprite_be.member.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.never;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;

import org.olaz.instasprite_be.member.dto.EditProfileRequest;
import org.olaz.instasprite_be.member.dto.EditProfileResponse;
import org.olaz.instasprite_be.member.dto.MenuMemberProfile;
import org.olaz.instasprite_be.member.entity.Member;
import org.olaz.instasprite_be.global.enums.MemberProvider;
import org.olaz.instasprite_be.member.dto.SetPasswordRequest;
import org.olaz.instasprite_be.member.exception.UsernameAlreadyExistException;
import org.olaz.instasprite_be.member.repository.MemberRepository;
import org.olaz.instasprite_be.global.error.exception.BusinessException;
import org.olaz.instasprite_be.global.error.exception.InvalidInputException;
import org.olaz.instasprite_be.global.util.AuthUtil;
import org.olaz.instasprite_be.global.vo.Image;
import org.olaz.instasprite_be.global.vo.ImageType;
import org.olaz.instasprite_be.infra.storage.ImageUploader;

@ExtendWith(MockitoExtension.class)
@DisplayName("MemberService Unit Tests")
class MemberServiceTest {

    @InjectMocks
    private MemberService memberService;

    @Mock private AuthUtil authUtil;
    @Mock private MemberRepository memberRepository;
    @Mock private ImageUploader imageUploader;
    @Mock private org.springframework.security.crypto.password.PasswordEncoder passwordEncoder;

    private long memberIdCounter = 1L;

    private Member createMember() {
        Member member = Member.builder()
                .username("testuser")
                .name("testuser")
                .email("test@example.com")
                .provider(MemberProvider.LOCAL)
                .build();
        ReflectionTestUtils.setField(member, "id", memberIdCounter++);
        return member;
    }

    private Member createGoogleMember() {
        Member member = Member.builder()
                .username("googleuser")
                .name("Google User")
                .email("google@example.com")
                .provider(MemberProvider.GOOGLE)
                .build();
        ReflectionTestUtils.setField(member, "id", memberIdCounter++);
        return member;
    }

    @Nested
    @DisplayName("getMenuMemberProfile")
    class GetMenuProfile {

        @Test
        @DisplayName("should return menu profile for logged-in user")
        void getMenuMemberProfile_success() {
            Member member = createMember();
            given(authUtil.getLoginMember()).willReturn(member);

            MenuMemberProfile profile = memberService.getMenuMemberProfile();

            assertThat(profile).isNotNull();
            assertThat(profile.getMemberUsername()).isEqualTo("testuser");
        }
    }

    @Nested
    @DisplayName("getEditProfile")
    class GetEditProfile {

        @Test
        @DisplayName("should return editable profile data")
        void getEditProfile_success() {
            Member member = createMember();
            given(authUtil.getLoginMember()).willReturn(member);

            EditProfileResponse response = memberService.getEditProfile();

            assertThat(response).isNotNull();
            assertThat(response.getMemberUsername()).isEqualTo("testuser");
        }
    }

    @Nested
    @DisplayName("editProfile")
    class EditProfile {

        @Test
        @DisplayName("should update profile fields and trim whitespace")
        void editProfile_trimAndSuccess() {
            Member member = createMember();
            given(authUtil.getLoginMember()).willReturn(member);
            given(memberRepository.existsByUsername("newname")).willReturn(false);

            EditProfileRequest request = new EditProfileRequest(
                    "  newname  ", "  New Name  ", "  Hello world  ", "  new@example.com  ");

            memberService.editProfile(request);

            assertThat(member.getUsername()).isEqualTo("newname");
            assertThat(member.getName()).isEqualTo("New Name");
            assertThat(member.getEmail()).isEqualTo("new@example.com");
            assertThat(member.getIntroduce()).isEqualTo("Hello world");
        }

        @Test
        @DisplayName("should sanitize HTML from introduction")
        void editProfile_sanitizeHtml() {
            Member member = createMember();
            given(authUtil.getLoginMember()).willReturn(member);

            EditProfileRequest request = new EditProfileRequest(
                    "testuser", "Name", "<script>alert(1)</script>Hello <b>world</b>", "test@example.com");

            memberService.editProfile(request);

            assertThat(member.getIntroduce()).isEqualTo("alert(1)Hello world");
        }

        @Test
        @DisplayName("should allow keeping same username")
        void editProfile_sameUsername_success() {
            Member member = createMember();
            given(authUtil.getLoginMember()).willReturn(member);
            given(memberRepository.existsByUsername("testuser")).willReturn(true);

            EditProfileRequest request = new EditProfileRequest(
                    "testuser", "Updated Name", "Bio", "test@example.com");

            memberService.editProfile(request);

            assertThat(member.getName()).isEqualTo("Updated Name");
        }

        @Test
        @DisplayName("should throw when new username already taken by another user")
        void editProfile_duplicateUsername_throws() {
            Member member = createMember();
            given(authUtil.getLoginMember()).willReturn(member);
            given(memberRepository.existsByUsername("takenname")).willReturn(true);

            EditProfileRequest request = new EditProfileRequest(
                    "takenname", "Name", "Bio", "test@example.com");

            assertThatThrownBy(() -> memberService.editProfile(request))
                    .isInstanceOf(UsernameAlreadyExistException.class);
        }
    }

    @Nested
    @DisplayName("Image Upload")
    class ImageUpload {

        @Test
        @DisplayName("should throw on empty file")
        void uploadImage_emptyFile_throws() {
            MockMultipartFile file = new MockMultipartFile("file", new byte[0]);

            assertThatThrownBy(() -> memberService.uploadMemberImage(file))
                    .isInstanceOf(org.olaz.instasprite_be.global.error.exception.BusinessException.class);
        }

        @Test
        @DisplayName("should throw on file too large")
        void uploadImage_tooLarge_throws() {
            byte[] largeContent = new byte[6 * 1024 * 1024]; // 6MB
            MockMultipartFile file = new MockMultipartFile("file", "test.jpg", "image/jpeg", largeContent);

            assertThatThrownBy(() -> memberService.uploadMemberImage(file))
                    .isInstanceOf(org.olaz.instasprite_be.global.error.exception.BusinessException.class);
        }

        @Test
        @DisplayName("should throw on invalid content type")
        void uploadImage_invalidType_throws() {
            MockMultipartFile file = new MockMultipartFile("file", "test.txt", "text/plain", "hello".getBytes());

            assertThatThrownBy(() -> memberService.uploadMemberImage(file))
                    .isInstanceOf(org.olaz.instasprite_be.global.error.exception.NotSupportedImageTypeException.class);
        }

        @Test
        @DisplayName("should upload valid image successfully")
        void uploadImage_success() {
            Member member = createMember();
            given(authUtil.getLoginMember()).willReturn(member);
            MockMultipartFile file = new MockMultipartFile("file", "test.jpg", "image/jpeg", "image content".getBytes());
            Image newImage = Image.builder()
                    .imageName("test")
                    .imageType(ImageType.JPEG)
                    .imageUrl("new-url")
                    .imageUUID("uuid")
                    .build();

            given(imageUploader.uploadImage(any(), anyString())).willReturn(newImage);

            memberService.uploadMemberImage(file);

            verify(imageUploader).deleteImage(any(Image.class), anyString());
            verify(memberRepository).save(member);
            assertThat(member.getImage().getImageUrl()).isEqualTo("new-url");
        }
    }

    @Nested
    @DisplayName("isUsernameAvailable")
    class UsernameAvailability {

        @Test
        @DisplayName("should return true when username is available")
        void available() {
            given(memberRepository.existsByUsername("newname")).willReturn(false);
            assertThat(memberService.isUsernameAvailable("newname")).isTrue();
        }

        @Test
        @DisplayName("should return false when username is taken")
        void taken() {
            given(memberRepository.existsByUsername("taken")).willReturn(true);
            assertThat(memberService.isUsernameAvailable("taken")).isFalse();
        }
    }

    @Nested
    @DisplayName("setPasswordForGoogleAccount")
    class SetPasswordForGoogleAccountTests {

        @Test
        @DisplayName("should set password for GOOGLE only account and upgrade to LINKED")
        void success() {
            Member member = createGoogleMember();
            given(authUtil.getLoginMember()).willReturn(member);
            SetPasswordRequest request = new SetPasswordRequest("newPassword123");
            given(passwordEncoder.encode("newPassword123")).willReturn("encodedPassword");

            memberService.setPasswordForGoogleAccount(request);

            verify(passwordEncoder).encode("newPassword123");
            verify(memberRepository).save(member);
            assertThat(member.getPassword()).isEqualTo("encodedPassword");
            assertThat(member.getProvider()).isEqualTo(MemberProvider.LINKED);
        }

        @Test
        @DisplayName("should throw BusinessException if account already has local credentials")
        void throwsWhenAlreadyHasLocalCredentials() {
            Member member = createMember(); // LOCAL member
            member.updatePassword("existingPassword"); // Give it a password
            given(authUtil.getLoginMember()).willReturn(member);
            SetPasswordRequest request = new SetPasswordRequest("newPassword123");

            assertThatThrownBy(() -> memberService.setPasswordForGoogleAccount(request))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining("Invalid input");
        }
    }
}
