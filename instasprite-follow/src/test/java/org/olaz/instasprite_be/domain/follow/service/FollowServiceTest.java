package org.olaz.instasprite_be.domain.follow.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.olaz.instasprite_be.domain.follow.dto.FollowerDto;
import org.olaz.instasprite_be.domain.follow.entity.Follow;
import org.olaz.instasprite_be.domain.follow.exception.FollowMyselfFailException;
import org.olaz.instasprite_be.domain.follow.exception.UnfollowFailException;
import org.olaz.instasprite_be.domain.follow.exception.UnfollowMyselfFailException;
import org.olaz.instasprite_be.domain.follow.repository.FollowRepository;
import org.olaz.instasprite_be.domain.member.entity.Member;
import org.olaz.instasprite_be.domain.member.repository.MemberRepository;
import org.olaz.instasprite_be.global.enums.MemberProvider;
import org.olaz.instasprite_be.global.error.exception.EntityAlreadyExistException;
import org.olaz.instasprite_be.global.error.exception.EntityNotFoundException;
import org.olaz.instasprite_be.global.util.AuthUtil;
import org.olaz.instasprite_be.infra.messaging.EventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
@DisplayName("FollowService Unit Tests")
class FollowServiceTest {

    @InjectMocks
    private FollowService followService;

    @Mock
    private FollowRepository followRepository;
    @Mock
    private MemberRepository memberRepository;
    @Mock
    private AuthUtil authUtil;
    @Mock
    private EventPublisher eventPublisher;

    private Member memberA;
    private Member memberB;

    private long memberIdCounter = 1L;

    private Member createMember(String username) {
        Member member = Member.builder()
                .username(username)
                .name(username)
                .email(username + "@example.com")
                .provider(MemberProvider.LOCAL)
                .build();
        ReflectionTestUtils.setField(member, "id", memberIdCounter++);
        return member;
    }

    @BeforeEach
    void setUp() {
        memberA = createMember("userA");
        memberB = createMember("userB");

    }

    @Nested
    @DisplayName("follow")
    class FollowTests {

        @Test
        @DisplayName("should follow another user successfully")
        void follow_success() {
            given(authUtil.getLoginMemberId()).willReturn(1L);
            given(memberRepository.findById(1L)).willReturn(Optional.of(memberA));
            given(memberRepository.findByUsername("userB")).willReturn(Optional.of(memberB));
            given(followRepository.existsByMemberIdAndFollowMemberId(any(), any())).willReturn(false);

            boolean result = followService.follow("userB");

            assertThat(result).isTrue();
            verify(followRepository).save(any(Follow.class));
        }

        @Test
        @DisplayName("should throw when trying to follow yourself")
        void follow_self_throws() {
            given(authUtil.getLoginMemberId()).willReturn(1L);
            given(memberRepository.findById(1L)).willReturn(Optional.of(memberA));
            given(memberRepository.findByUsername("userA")).willReturn(Optional.of(memberA));

            assertThatThrownBy(() -> followService.follow("userA"))
                    .isInstanceOf(FollowMyselfFailException.class);

            verify(followRepository, never()).save(any());
        }

        @Test
        @DisplayName("should throw when already following")
        void follow_duplicate_throws() {
            given(authUtil.getLoginMemberId()).willReturn(1L);
            given(memberRepository.findById(1L)).willReturn(Optional.of(memberA));
            given(memberRepository.findByUsername("userB")).willReturn(Optional.of(memberB));
            given(followRepository.existsByMemberIdAndFollowMemberId(any(), any())).willReturn(true);

            assertThatThrownBy(() -> followService.follow("userB"))
                    .isInstanceOf(EntityAlreadyExistException.class);

            verify(followRepository, never()).save(any());
        }

        @Test
        @DisplayName("should throw when target user not found")
        void follow_targetNotFound_throws() {
            given(authUtil.getLoginMemberId()).willReturn(1L);
            given(memberRepository.findById(1L)).willReturn(Optional.of(memberA));
            given(memberRepository.findByUsername("unknown")).willReturn(Optional.empty());

            assertThatThrownBy(() -> followService.follow("unknown"))
                    .isInstanceOf(EntityNotFoundException.class);
        }
    }

    @Nested
    @DisplayName("unfollow")
    class UnfollowTests {

        @Test
        @DisplayName("should unfollow successfully")
        void unfollow_success() {
            Follow follow = new Follow(memberA, memberB);

            given(authUtil.getLoginMemberId()).willReturn(1L);
            given(memberRepository.findByUsername("userB")).willReturn(Optional.of(memberB));
            given(followRepository.findByMemberIdAndFollowMemberId(1L, memberB.getId()))
                    .willReturn(Optional.of(follow));

            boolean result = followService.unfollow("userB");

            assertThat(result).isTrue();
            verify(followRepository).delete(follow);
        }

        @Test
        @DisplayName("should throw when trying to unfollow yourself")
        void unfollow_self_throws() {
            given(authUtil.getLoginMemberId()).willReturn(1L);
            given(memberRepository.findByUsername("userA")).willReturn(Optional.of(memberA));

            assertThatThrownBy(() -> followService.unfollow("userA"))
                    .isInstanceOf(UnfollowMyselfFailException.class);
        }

        @Test
        @DisplayName("should throw when not currently following")
        void unfollow_notFollowing_throws() {
            given(authUtil.getLoginMemberId()).willReturn(1L);
            given(memberRepository.findByUsername("userB")).willReturn(Optional.of(memberB));
            given(followRepository.findByMemberIdAndFollowMemberId(1L, memberB.getId()))
                    .willReturn(Optional.empty());

            assertThatThrownBy(() -> followService.unfollow("userB"))
                    .isInstanceOf(UnfollowFailException.class);
        }
    }

    @Nested
    @DisplayName("Pagination and Counts")
    class PaginationAndCounts {

        @Test
        @DisplayName("should get paginated followings")
        void getFollowings_success() {
            Pageable pageable = PageRequest.of(0, 10);
            Page<FollowerDto> mockPage = new PageImpl<>(java.util.Collections.emptyList());

            given(authUtil.getLoginMemberId()).willReturn(1L);
            given(memberRepository.findByUsername("userB")).willReturn(Optional.of(memberB));
            given(followRepository.findFollowings(1L, memberB.getId(), pageable)).willReturn(mockPage);

            Page<FollowerDto> result = followService.getFollowings("userB", pageable);

            assertThat(result).isNotNull();
            verify(followRepository).findFollowings(1L, memberB.getId(), pageable);
        }

        @Test
        @DisplayName("should get paginated followers")
        void getFollowers_success() {
            Pageable pageable = PageRequest.of(0, 10);
            Page<FollowerDto> mockPage = new PageImpl<>(java.util.Collections.emptyList());

            given(authUtil.getLoginMemberId()).willReturn(1L);
            given(memberRepository.findByUsername("userA")).willReturn(Optional.of(memberA));
            given(followRepository.findFollowers(1L, memberA.getId(), pageable)).willReturn(mockPage);

            Page<FollowerDto> result = followService.getFollowers("userA", pageable);

            assertThat(result).isNotNull();
            verify(followRepository).findFollowers(1L, memberA.getId(), pageable);
        }

        @Test
        @DisplayName("should return count of followers and followings")
        void counts_success() {
            given(memberRepository.findByUsername("userA")).willReturn(Optional.of(memberA));
            given(followRepository.countByMemberId(memberA.getId())).willReturn(5);
            given(followRepository.countByFollowMemberId(memberA.getId())).willReturn(10);

            long followings = followService.countFollowings("userA");
            long followers = followService.countFollowers("userA");

            assertThat(followings).isEqualTo(5L);
            assertThat(followers).isEqualTo(10L);
        }
    }
}
