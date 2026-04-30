package org.olaz.instasprite_be.feed.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.olaz.instasprite_be.feed.entity.Post;
import org.olaz.instasprite_be.feed.entity.PostLike;
import org.olaz.instasprite_be.feed.repository.PostLikeRepository;
import org.olaz.instasprite_be.feed.repository.PostRepository;
import org.olaz.instasprite_be.follow.service.FollowService;
import org.olaz.instasprite_be.member.entity.Member;
import org.olaz.instasprite_be.global.enums.MemberProvider;
import org.olaz.instasprite_be.global.error.exception.EntityAlreadyExistException;
import org.olaz.instasprite_be.global.error.exception.EntityNotFoundException;
import org.olaz.instasprite_be.global.util.AuthUtil;
import org.olaz.instasprite_be.infra.messaging.EventPublisher;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
@DisplayName("PostLikeService Unit Tests")
class PostLikeServiceTest {

    @InjectMocks
    private PostLikeService postLikeService;

    @Mock
    private PostLikeRepository postLikeRepository;
    @Mock
    private PostRepository postRepository;
    @Mock
    private AuthUtil authUtil;
    @Mock
    private FollowService followService;
    @Mock
    private EventPublisher eventPublisher;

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

    @Nested
    @DisplayName("likePost")
    class LikePost {

        @Test
        @DisplayName("should like post successfully")
        void likePost_success() {
            Member member = createMember("user");
            Post post = Post.builder().content("Post").member(member).build();

            given(postRepository.findWithMemberById(1L)).willReturn(Optional.of(post));
            given(authUtil.getLoginMember()).willReturn(member);
            given(postLikeRepository.findByMemberAndPost(member, post)).willReturn(Optional.empty());

            postLikeService.likePost(1L);

            verify(postLikeRepository).save(any(PostLike.class));
        }

        @Test
        @DisplayName("should throw when already liked")
        void likePost_duplicate_throws() {
            Member member = createMember("user");
            Post post = Post.builder().content("Post").member(member).build();

            given(postRepository.findWithMemberById(1L)).willReturn(Optional.of(post));
            given(authUtil.getLoginMember()).willReturn(member);
            given(postLikeRepository.findByMemberAndPost(member, post))
                    .willReturn(Optional.of(new PostLike(member, post)));

            assertThatThrownBy(() -> postLikeService.likePost(1L))
                    .isInstanceOf(EntityAlreadyExistException.class);
        }
    }

    @Nested
    @DisplayName("unlikePost")
    class UnlikePost {

        @Test
        @DisplayName("should unlike post successfully")
        void unlikePost_success() {
            Member member = createMember("user");
            Post post = Post.builder().content("Post").member(member).build();
            PostLike postLike = new PostLike(member, post);

            given(postRepository.findWithMemberById(1L)).willReturn(Optional.of(post));
            given(authUtil.getLoginMember()).willReturn(member);
            given(postLikeRepository.findByMemberAndPost(member, post))
                    .willReturn(Optional.of(postLike));

            postLikeService.unlikePost(1L);

            verify(postLikeRepository).delete(postLike);
        }

        @Test
        @DisplayName("should throw when like not found")
        void unlikePost_notLiked_throws() {
            Member member = createMember("user");
            Post post = Post.builder().content("Post").member(member).build();

            given(postRepository.findWithMemberById(1L)).willReturn(Optional.of(post));
            given(authUtil.getLoginMember()).willReturn(member);
            given(postLikeRepository.findByMemberAndPost(member, post))
                    .willReturn(Optional.empty());

            assertThatThrownBy(() -> postLikeService.unlikePost(1L))
                    .isInstanceOf(EntityNotFoundException.class);
        }
    }
}
