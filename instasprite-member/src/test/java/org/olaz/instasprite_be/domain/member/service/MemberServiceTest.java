package org.olaz.instasprite_be.domain.member.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.olaz.instasprite_be.domain.member.dto.EditProfileRequest;
import org.olaz.instasprite_be.domain.member.dto.EditProfileResponse;
import org.olaz.instasprite_be.domain.member.dto.MenuMemberProfile;
import org.olaz.instasprite_be.domain.member.entity.Member;
import org.olaz.instasprite_be.global.enums.MemberProvider;
import org.olaz.instasprite_be.domain.member.exception.UsernameAlreadyExistException;
import org.olaz.instasprite_be.domain.member.repository.MemberRepository;
import org.olaz.instasprite_be.global.util.AuthUtil;
import org.olaz.instasprite_be.infra.storage.ImageUploader;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
@DisplayName("MemberService Unit Tests")
class MemberServiceTest {

    @InjectMocks
    private MemberService memberService;

    @Mock private AuthUtil authUtil;
    @Mock private MemberRepository memberRepository;
    @Mock private ImageUploader imageUploader;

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
        }
    }

    @Nested
    @DisplayName("editProfile")
    class EditProfile {

        @Test
        @DisplayName("should update profile fields successfully")
        void editProfile_success() {
            Member member = createMember();
            given(authUtil.getLoginMember()).willReturn(member);
            given(memberRepository.existsByUsername("newname")).willReturn(false);

            EditProfileRequest request = new EditProfileRequest(
                    "newname", "New Name", "Hello world", "new@example.com");

            memberService.editProfile(request);

            assertThat(member.getUsername()).isEqualTo("newname");
            assertThat(member.getName()).isEqualTo("New Name");
            assertThat(member.getIntroduce()).isEqualTo("Hello world");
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
}
