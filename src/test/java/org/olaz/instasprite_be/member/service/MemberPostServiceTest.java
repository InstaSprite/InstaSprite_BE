package org.olaz.instasprite_be.member.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;

import java.util.Collections;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.olaz.instasprite_be.feed.dto.MemberPostDto;
import org.olaz.instasprite_be.feed.dto.PostImageDto;
import org.olaz.instasprite_be.feed.entity.Post;
import org.olaz.instasprite_be.feed.repository.PostImageRepository;
import org.olaz.instasprite_be.feed.repository.PostRepository;
import org.olaz.instasprite_be.feed.service.PostLikeService;
import org.olaz.instasprite_be.follow.dto.FollowDto;
import org.olaz.instasprite_be.follow.repository.FollowRepository;
import org.olaz.instasprite_be.member.dto.MiniProfileResponse;
import org.olaz.instasprite_be.member.dto.UserProfileResponse;
import org.olaz.instasprite_be.member.entity.Member;
import org.olaz.instasprite_be.member.repository.MemberProfileRepository;
import org.olaz.instasprite_be.member.repository.MemberRepository;
import org.olaz.instasprite_be.global.error.exception.EntityNotFoundException;
import org.olaz.instasprite_be.global.util.AuthUtil;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
@DisplayName("MemberPostService Unit Tests")
class MemberPostServiceTest {

    @Mock private AuthUtil authUtil;
    @Mock private MemberRepository memberRepository;
    @Mock private MemberProfileRepository memberProfileRepository;
    @Mock private FollowRepository followRepository;
    @Mock private PostRepository postRepository;
    @Mock private PostImageRepository postImageRepository;
    @Mock private PostLikeService postLikeService;

    @InjectMocks
    private MemberPostService memberPostService;

    private Member createMember(Long id, String username) {
        Member member = Member.builder()
                .username(username)
                .build();
        ReflectionTestUtils.setField(member, "id", id);
        return member;
    }

    @Test
    @DisplayName("getMemberPostDtoPageWithoutLogin should return posts without login context")
    void getMemberPostDtoPageWithoutLogin_success() {
        Member targetMember = createMember(2L, "targetUser");
        given(memberRepository.findByUsername("targetUser")).willReturn(Optional.of(targetMember));

        MemberPostDto postDto = MemberPostDto.builder()
                .postId(100L)
                .member(targetMember)
                .build();
        Page<MemberPostDto> page = new PageImpl<>(List.of(postDto));

        given(memberProfileRepository.findMemberPostDtoPageByLoginMemberIdAndTargetUsername(eq(-1L), eq("targetUser"), any(Pageable.class)))
                .willReturn(page);

        PostImageDto imageDto = new PostImageDto(100L, 1L, "image.jpg", "alt", 800, 600, null);
        given(postImageRepository.findAllPostImageDtoByPostIdIn(List.of(100L)))
                .willReturn(List.of(imageDto));

        Page<MemberPostDto> result = memberPostService.getMemberPostDtoPageWithoutLogin("targetUser", 10, 0);

        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().get(0).getPostImage().getPostImageUrl()).isEqualTo("image.jpg");
    }

    @Test
    @DisplayName("getMemberPostDtoPage should throw if user not found")
    void getMemberPostDtoPage_userNotFound_throws() {
        Member loginMember = createMember(1L, "loginUser");
        given(authUtil.getLoginMember()).willReturn(loginMember);
        given(memberRepository.findByUsername("unknown")).willReturn(Optional.empty());

        assertThatThrownBy(() -> memberPostService.getMemberPostDtoPage("unknown", 10, 0))
                .isInstanceOf(EntityNotFoundException.class);
    }

    @Test
    @DisplayName("getMemberSavedPostPage should return saved posts for logged in user")
    void getMemberSavedPostPage_success() {
        Member loginMember = createMember(1L, "loginUser");
        given(authUtil.getLoginMember()).willReturn(loginMember);

        MemberPostDto postDto = MemberPostDto.builder()
                .postId(200L)
                .member(createMember(2L, "otherUser"))
                .postLikeFlag(true)
                .postLikesCount(5)
                .build();
        Page<MemberPostDto> page = new PageImpl<>(List.of(postDto));

        given(memberProfileRepository.findMemberSavedPostDtoPageByLoginMemberId(eq(1L), any(Pageable.class)))
                .willReturn(page);

        given(postImageRepository.findAllPostImageDtoByPostIdIn(List.of(200L)))
                .willReturn(Collections.emptyList());

        Page<MemberPostDto> result = memberPostService.getMemberSavedPostPage(10, 0);

        assertThat(result.getContent()).hasSize(1);
    }

    @Test
    @DisplayName("getMiniProfile should return correct mini profile DTO")
    void getMiniProfile_success() {
        given(authUtil.getLoginMemberId()).willReturn(1L);
        
        Member targetMember = createMember(2L, "targetUser");
        given(memberRepository.findByUsername("targetUser")).willReturn(Optional.of(targetMember));

        MiniProfileResponse response = new MiniProfileResponse("targetUser", "Target", null, false, false, 1L, 1L, 1L, false);
        given(memberProfileRepository.findMiniProfileByLoginMemberIdAndTargetUsername(1L, "targetUser"))
                .willReturn(response);

        given(followRepository.findFollowingMemberFollowList(1L, "targetUser")).willReturn(Collections.emptyList());

        Post post = Post.builder().member(targetMember).build();
        ReflectionTestUtils.setField(post, "id", 300L);
        given(postRepository.findTop3ByMemberIdOrderByIdDesc(2L)).willReturn(List.of(post));

        PostImageDto imageDto = new PostImageDto(300L, 1L, "mini.jpg", "alt", 800, 600, null);
        given(postImageRepository.findAllPostImageDtoByPostIdIn(List.of(300L)))
                .willReturn(List.of(imageDto));

        MiniProfileResponse result = memberPostService.getMiniProfile("targetUser");

        assertThat(result.getMemberPosts()).hasSize(1);
        assertThat(result.getMemberPosts().get(0).getPostImageUrl()).isEqualTo("mini.jpg");
    }

    @Test
    @DisplayName("getUserProfileWithoutLogin should return profile without login context")
    void getUserProfileWithoutLogin_success() {
        Member targetMember = createMember(2L, "targetUser");
        given(memberRepository.findByUsername("targetUser")).willReturn(Optional.of(targetMember));

        UserProfileResponse profile = new UserProfileResponse("targetUser", "Target", null, false, false, "bio", 1L, 1L, 1L, false, false);
        given(memberProfileRepository.findUserProfileByLoginMemberIdAndTargetUsername(-1L, "targetUser"))
                .willReturn(profile);

        given(followRepository.findFollowingMemberFollowList(-1L, "targetUser")).willReturn(Collections.emptyList());

        UserProfileResponse result = memberPostService.getUserProfileWithoutLogin("targetUser");

        assertThat(result).isNotNull();
    }
}
