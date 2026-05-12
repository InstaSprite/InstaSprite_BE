package org.olaz.instasprite_be.feed.service;

import static org.olaz.instasprite_be.global.error.ErrorCode.*;
import static java.util.stream.Collectors.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;

import org.olaz.instasprite_be.feed.dto.CommentDto;
import org.olaz.instasprite_be.feed.dto.CommentUploadRequest;
import org.olaz.instasprite_be.feed.dto.CommentUploadResponse;
import org.olaz.instasprite_be.feed.entity.Comment;
import org.olaz.instasprite_be.feed.entity.CommentLike;
import org.olaz.instasprite_be.feed.entity.Post;
import org.olaz.instasprite_be.feed.exception.CantDeleteCommentException;
import org.olaz.instasprite_be.feed.exception.CantUploadCommentException;
import org.olaz.instasprite_be.feed.exception.CantUploadReplyException;
import org.olaz.instasprite_be.feed.repository.CommentLikeRepository;
import org.olaz.instasprite_be.feed.repository.CommentRepository;
import org.olaz.instasprite_be.feed.repository.PostLikeRepository;
import org.olaz.instasprite_be.feed.repository.PostRepository;
import org.olaz.instasprite_be.member.dto.LikeMemberDto;
import org.olaz.instasprite_be.member.dto.MemberDto;
import org.olaz.instasprite_be.member.entity.Member;
import org.olaz.instasprite_be.member.exception.EmailNotVerifiedException;
import org.olaz.instasprite_be.member.repository.MemberRepository;
import org.olaz.instasprite_be.global.error.exception.EntityAlreadyExistException;
import org.olaz.instasprite_be.global.error.exception.EntityNotFoundException;
import org.olaz.instasprite_be.global.event.CommentCreatedEvent;
import org.olaz.instasprite_be.global.event.CommentLikedEvent;
import org.olaz.instasprite_be.global.event.CommentMentionedEvent;
import org.olaz.instasprite_be.global.event.CommentUnlikedEvent;
import org.olaz.instasprite_be.global.util.AuthUtil;
import org.olaz.instasprite_be.global.util.StringExtractUtil;
import org.olaz.instasprite_be.infra.messaging.EventPublisher;

@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class CommentService {

	private final AuthUtil authUtil;
	private final PostRepository postRepository;
	private final CommentRepository commentRepository;
	private final PostLikeRepository postLikeRepository;
	private final CommentLikeRepository commentLikeRepository;
	private final CommentLikeService commentLikeService;
	private final StringExtractUtil stringExtractUtil;
	private final MemberRepository memberRepository;
	private final EventPublisher eventPublisher;

	@Transactional
	public CommentUploadResponse uploadComment(CommentUploadRequest request) {
		final Post post = getPostWithMember(request.getPostId());

		if (!post.isCommentFlag()) {
			throw new CantUploadCommentException();
		}

		final Member loginMember = authUtil.getLoginMember();
		if (!loginMember.isEmailVerified()) {
			throw new EmailNotVerifiedException();
		}
		final Optional<Comment> parent = commentRepository.findById(request.getParentId());
		final boolean isRootComment = parent.isEmpty();
		final Comment comment = commentRepository.save(
			new Comment(isRootComment ? null : parent.get(), loginMember, post, request.getContent()));

		if (!isRootComment && parent.get().getParent() != null) {
			throw new CantUploadReplyException();
		}

		Long parentCommentOwnerId = isRootComment ? null : parent.get().getMember().getId();

		eventPublisher.publish(new CommentCreatedEvent(
			comment.getId(), post.getId(), post.getMember().getId(), loginMember.getId(), parentCommentOwnerId, comment.getContent()));
			
		final List<String> mentionedUsernames = stringExtractUtil.extractMentions(comment.getContent());
		if (!mentionedUsernames.isEmpty()) {
			final List<String> existentUsernames = memberRepository.findAllByUsernameIn(mentionedUsernames).stream()
				.map(Member::getUsername)
				.toList();
			if (!existentUsernames.isEmpty()) {
				eventPublisher.publish(new CommentMentionedEvent(
					post.getId(), comment.getId(), loginMember.getId(), existentUsernames));
			}
		}

		final CommentDto commentDto = new CommentDto(
			comment.getId(),
			comment.getMember(),
			comment.getContent(),
			comment.getUploadDate()
		);
		setMentionAndHashtagList(List.of(commentDto));
		return new CommentUploadResponse(commentDto);
	}

	@Transactional
	public void deleteComment(Long commentId) {
		final Member loginMember = authUtil.getLoginMember();
		final Comment comment = getCommentWithPostAndMember(commentId);

		if (!comment.getMember().getId().equals(loginMember.getId())) {
			throw new CantDeleteCommentException();
		}

		final boolean isRootComment = comment.getParent() == null;
		final List<Comment> comments = new ArrayList<>();
		comments.add(comment);

		if (isRootComment) {
			comments.addAll(commentRepository.findAllByParent(comment));
		}

		commentLikeService.deleteAll(comments);
		commentRepository.deleteAll(comments.subList(1, comments.size()));
		commentRepository.delete(comment);
	}

	public Page<CommentDto> getCommentDtoPage(Long postId, int page) {
		final Member loginMember = authUtil.getLoginMember();
		page = (page == 0 ? 0 : page - 1);
		final Pageable pageable = PageRequest.of(page, 10);

		final Page<CommentDto> commentDtoPage = commentRepository.findCommentDtoPageByMemberIdAndPostId(
			loginMember.getId(), postId, pageable);
		final List<CommentDto> commentDtos = commentDtoPage.getContent();
		final List<MemberDto> memberDtos = commentDtos.stream()
			.map(CommentDto::getMember)
			.toList();
		setMentionAndHashtagList(commentDtos);

		return commentDtoPage;
	}

	public Page<CommentDto> getCommentDtoPageWithoutLogin(Long postId, int page) {
		page = (page == 0 ? 0 : page - 1);
		final Pageable pageable = PageRequest.of(page, 10);

		final Page<CommentDto> commentDtoPage = commentRepository.findCommentDtoPageWithoutLoginByPostId(postId,
			pageable);
		final List<CommentDto> commentDtos = commentDtoPage.getContent();
		final List<MemberDto> memberDtos = commentDtos.stream()
			.map(CommentDto::getMember)
			.toList();
		setMentionAndHashtagList(commentDtos);

		return commentDtoPage;
	}

	public Page<CommentDto> getReplyDtoPage(Long commentId, int page) {
		final Member loginMember = authUtil.getLoginMember();
		page = (page == 0 ? 0 : page - 1);
		final Pageable pageable = PageRequest.of(page, 10);

		final Page<CommentDto> replyDtoPage = commentRepository.findReplyDtoPageByMemberIdAndCommentId(
			loginMember.getId(), commentId,
			pageable);
		final List<CommentDto> commentDtos = replyDtoPage.getContent();
		final List<MemberDto> memberDtos = commentDtos.stream()
			.map(CommentDto::getMember)
			.toList();
		setMentionAndHashtagList(commentDtos);

		return replyDtoPage;
	}

	public Page<CommentDto> getReplyDtoPageWithoutLogin(Long commentId, int page) {
		page = (page == 0 ? 0 : page - 1);
		final Pageable pageable = PageRequest.of(page, 10);

		final Page<CommentDto> replyDtoPage = commentRepository.findReplyDtoPageByMemberIdAndCommentId(
			-1L, commentId, pageable);
		final List<CommentDto> commentDtos = replyDtoPage.getContent();
		setMentionAndHashtagList(commentDtos);

		return replyDtoPage;
	}

	@Transactional
	public void likeComment(Long commentId) {
		final Comment comment = getCommentWithPostAndMember(commentId);
		final Member loginMember = authUtil.getLoginMember();

		if (commentLikeRepository.findByMemberAndComment(loginMember, comment).isPresent())
			throw new EntityAlreadyExistException(COMMENT_LIKE_ALREADY_EXIST);

		commentLikeRepository.save(new CommentLike(loginMember, comment));
		eventPublisher.publish(new CommentLikedEvent(
			commentId, comment.getPost().getId(), comment.getMember().getId(), loginMember.getId()));
	}

	@Transactional
	public void unlikeComment(Long commentId) {
		final Comment comment = getCommentWithMember(commentId);
		final Member loginMember = authUtil.getLoginMember();
		final CommentLike commentLike = getCommentLike(loginMember, comment);
		commentLikeRepository.delete(commentLike);
		eventPublisher.publish(new CommentUnlikedEvent(
			commentId, comment.getPost().getId(), comment.getMember().getId(), loginMember.getId()));
	}

	public Page<LikeMemberDto> getCommentLikeMembersDtoPage(Long commentId, int page, int size) {
		final Member loginMember = authUtil.getLoginMember();
		final Comment comment = commentRepository.findById(commentId)
			.orElseThrow(() -> new EntityNotFoundException(COMMENT_NOT_FOUND));
		page = (page == 0 ? 0 : page - 1);
		final Pageable pageable = PageRequest.of(page, size);

		Page<LikeMemberDto> likeMemberDtoPage = postLikeRepository.findCommentLikeMembersDtoPageExceptMeByCommentIdAndMemberId(
			pageable, commentId, loginMember.getId());

		if (commentLikeRepository.findByMemberAndComment(loginMember, comment).isPresent()) {
			final List<LikeMemberDto> likeMemberDtos = new ArrayList<>();
			likeMemberDtos.add(new LikeMemberDto(loginMember, false, false));
			likeMemberDtos.addAll(likeMemberDtoPage.getContent());
			likeMemberDtoPage = new PageImpl<>(likeMemberDtos, pageable, likeMemberDtoPage.getTotalElements() + 1);
		}
		final List<MemberDto> memberDtos = likeMemberDtoPage.getContent().stream()
			.map(LikeMemberDto::getMember)
			.toList();

		return likeMemberDtoPage;
	}

	@Transactional
	public void deleteAllInPost(Post post) {
		final List<Comment> comments = commentRepository.findAllByPost(post);
		commentRepository.deleteAll(comments);
//		recentCommentService.deleteAll(post);
	}

	public void setMentionAndHashtagList(List<CommentDto> commentDtos) {
		final List<String> mentionedUsernames = new ArrayList<>();
		commentDtos.forEach(commentDto -> mentionedUsernames.addAll(
			stringExtractUtil.extractMentionsWithExceptList(commentDto.getContent(), mentionedUsernames)));
		final List<String> existentUsernames = memberRepository.findAllByUsernameIn(mentionedUsernames).stream()
			.map(Member::getUsername)
			.toList();

		commentDtos.forEach(commentDto -> {
			final List<String> mentionsOfContent = stringExtractUtil.extractMentions(commentDto.getContent()).stream()
				.filter(existentUsernames::contains)
				.toList();
			commentDto.setMentionsOfContent(mentionsOfContent);

			final List<String> hashtagsOfContent = stringExtractUtil.extractHashtags(commentDto.getContent());
			commentDto.setHashtagsOfContent(hashtagsOfContent);
		});
	}

	private Post getPostWithMember(Long postId) {
		return postRepository.findWithMemberById(postId).orElseThrow(() -> new EntityNotFoundException(POST_NOT_FOUND));
	}

	private Comment getCommentWithPostAndMember(Long commentId) {
		return commentRepository.findWithPostAndMemberById(commentId)
			.orElseThrow(() -> new EntityNotFoundException(COMMENT_NOT_FOUND));
	}

	private Comment getCommentWithMember(Long commentId) {
		return commentRepository.findWithMemberById(commentId)
			.orElseThrow(() -> new EntityNotFoundException(COMMENT_NOT_FOUND));
	}

	private CommentLike getCommentLike(Member member, Comment comment) {
		return commentLikeRepository.findByMemberAndComment(member, comment)
			.orElseThrow(() -> new EntityNotFoundException(COMMENT_LIKE_NOT_FOUND));
	}

}
