package org.olaz.instasprite_be.domain.feed.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.olaz.instasprite_be.domain.feed.dto.CommentUploadRequest;
import org.olaz.instasprite_be.domain.feed.dto.CommentUploadResponse;
import org.olaz.instasprite_be.domain.feed.entity.Comment;
import org.olaz.instasprite_be.domain.feed.entity.Post;
import org.olaz.instasprite_be.domain.feed.exception.CantDeleteCommentException;
import org.olaz.instasprite_be.domain.feed.exception.CantUploadCommentException;
import org.olaz.instasprite_be.domain.feed.repository.CommentLikeRepository;
import org.olaz.instasprite_be.domain.feed.repository.CommentRepository;
import org.olaz.instasprite_be.domain.feed.repository.PostLikeRepository;
import org.olaz.instasprite_be.domain.feed.repository.PostRepository;
import org.olaz.instasprite_be.domain.member.entity.Member;
import org.olaz.instasprite_be.domain.member.repository.MemberRepository;
import org.olaz.instasprite_be.global.enums.MemberProvider;
import org.olaz.instasprite_be.global.error.exception.EntityNotFoundException;
import org.olaz.instasprite_be.global.util.AuthUtil;
import org.olaz.instasprite_be.global.util.StringExtractUtil;
import org.olaz.instasprite_be.infra.messaging.EventPublisher;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
@DisplayName("CommentService Unit Tests")
class CommentServiceTest {

    @InjectMocks
    private CommentService commentService;

    @Mock
    private AuthUtil authUtil;
    @Mock
    private PostRepository postRepository;
    @Mock
    private CommentRepository commentRepository;
    @Mock
    private PostLikeRepository postLikeRepository;
    @Mock
    private CommentLikeRepository commentLikeRepository;
    @Mock
    private CommentLikeService commentLikeService;
    @Mock
    private StringExtractUtil stringExtractUtil;
    @Mock
    private MemberRepository memberRepository;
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
    @DisplayName("uploadComment")
    class UploadComment {

        @Test
        @DisplayName("should upload root comment successfully")
        void uploadComment_success() {
            Member member = createMember("commenter");
            Post post = Post.builder()
                    .content("Post content")
                    .member(member)
                    .commentFlag(true)
                    .build();

            CommentUploadRequest request = new CommentUploadRequest(1L, 0L, "Nice post!");

            Comment savedComment = new Comment(null, member, post, "Nice post!");

            given(postRepository.findWithMemberById(1L)).willReturn(Optional.of(post));
            given(authUtil.getLoginMember()).willReturn(member);
            given(commentRepository.findById(0L)).willReturn(Optional.empty());
            given(commentRepository.save(any(Comment.class))).willReturn(savedComment);

            CommentUploadResponse response = commentService.uploadComment(request);

            assertThat(response).isNotNull();
            verify(commentRepository).save(any(Comment.class));
        }

        @Test
        @DisplayName("should throw when comments are disabled on post")
        void uploadComment_disabled_throws() {
            Post post = Post.builder()
                    .content("Post")
                    .member(createMember("owner"))
                    .commentFlag(false)
                    .build();

            CommentUploadRequest request = new CommentUploadRequest(1L, null, "Comment");

            given(postRepository.findWithMemberById(1L)).willReturn(Optional.of(post));

            assertThatThrownBy(() -> commentService.uploadComment(request))
                    .isInstanceOf(CantUploadCommentException.class);
        }
    }

    @Nested
    @DisplayName("deleteComment")
    class DeleteComment {

        @Test
        @DisplayName("should throw when user is not comment owner")
        void deleteComment_notOwner_throws() {
            Member owner = createMember("owner");
            Member other = createMember("other");
            Post post = Post.builder().content("Post").member(owner).commentFlag(true).build();
            Comment comment = new Comment(null, owner, post, "My comment");

            given(authUtil.getLoginMember()).willReturn(other);
            given(commentRepository.findWithPostAndMemberById(1L)).willReturn(Optional.of(comment));

            assertThatThrownBy(() -> commentService.deleteComment(1L))
                    .isInstanceOf(CantDeleteCommentException.class);
        }

        @Test
        @DisplayName("should throw when comment not found")
        void deleteComment_notFound_throws() {
            given(authUtil.getLoginMember()).willReturn(createMember("user"));
            given(commentRepository.findWithPostAndMemberById(999L)).willReturn(Optional.empty());

            assertThatThrownBy(() -> commentService.deleteComment(999L))
                    .isInstanceOf(EntityNotFoundException.class);
        }
    }
}
