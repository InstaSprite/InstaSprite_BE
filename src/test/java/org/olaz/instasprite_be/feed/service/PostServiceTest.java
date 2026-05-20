package org.olaz.instasprite_be.feed.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.olaz.instasprite_be.feed.entity.Post;
import org.olaz.instasprite_be.feed.exception.CantDeletePostException;
import org.olaz.instasprite_be.feed.repository.*;
import org.olaz.instasprite_be.member.entity.Member;
import org.olaz.instasprite_be.member.repository.MemberRepository;
import org.olaz.instasprite_be.global.enums.MemberProvider;
import org.olaz.instasprite_be.global.error.exception.EntityNotFoundException;
import org.olaz.instasprite_be.global.util.AuthUtil;
import org.olaz.instasprite_be.global.util.StringExtractUtil;
import org.olaz.instasprite_be.infra.messaging.EventPublisher;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
@DisplayName("PostService Unit Tests")
class PostServiceTest {

    @InjectMocks
    private PostService postService;

    @Mock
    private AuthUtil authUtil;
    @Mock
    private PostRepository postRepository;
    @Mock
    private MemberRepository memberRepository;
    @Mock
    private BookmarkService bookmarkService;
    @Mock
    private CommentService commentService;
    @Mock
    private PostLikeService postLikeService;
    @Mock
    private PostImageService postImageService;
    @Mock
    private StringExtractUtil stringExtractUtil;
    @Mock
    private EventPublisher eventPublisher;
    @Mock
    private org.olaz.instasprite_be.hashtag.service.HashtagService hashtagService;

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
    @DisplayName("delete")
    class DeletePost {

        @Test
        @DisplayName("should delete post when user is owner")
        void delete_success() {
            Member owner = createMember("owner");
            Post post = Post.builder()
                    .content("Test post")
                    .member(owner)
                    .build();

            given(authUtil.getLoginMember()).willReturn(owner);
            given(postRepository.findWithMemberById(1L)).willReturn(Optional.of(post));

            postService.delete(1L);

            verify(postRepository).delete(post);
            verify(postLikeService).deleteAll(post);
            verify(postImageService).deleteAll(post);
            verify(bookmarkService).deleteAll(post);
            verify(commentService).deleteAllInPost(post);
        }

        @Test
        @DisplayName("should throw when user is not post owner")
        void delete_notOwner_throws() {
            Member owner = createMember("owner");
            Member other = createMember("other");
            Post post = Post.builder()
                    .content("Test post")
                    .member(owner)
                    .build();

            given(authUtil.getLoginMember()).willReturn(other);
            given(postRepository.findWithMemberById(1L)).willReturn(Optional.of(post));

            assertThatThrownBy(() -> postService.delete(1L))
                    .isInstanceOf(CantDeletePostException.class);

            verify(postRepository, never()).delete(any());
        }

        @Test
        @DisplayName("should throw when post not found")
        void delete_postNotFound_throws() {
            Member member = createMember("user");
            given(authUtil.getLoginMember()).willReturn(member);
            given(postRepository.findWithMemberById(999L)).willReturn(Optional.empty());

            assertThatThrownBy(() -> postService.delete(999L))
                    .isInstanceOf(EntityNotFoundException.class);
        }
    }
}
