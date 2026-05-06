package org.olaz.instasprite_be.feed.service;

import static org.olaz.instasprite_be.global.error.ErrorCode.*;

import java.util.ArrayList;
import java.util.List;

import org.springframework.cache.annotation.CacheEvict;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import lombok.RequiredArgsConstructor;

import org.olaz.instasprite_be.feed.dto.PostUploadRequest;
import org.olaz.instasprite_be.feed.dto.PostUploadResponse;
import org.olaz.instasprite_be.feed.entity.Post;
import org.olaz.instasprite_be.feed.exception.CantDeletePostException;
import org.olaz.instasprite_be.feed.repository.PostRepository;
import org.olaz.instasprite_be.member.entity.Member;
import org.olaz.instasprite_be.member.exception.EmailNotVerifiedException;
import org.olaz.instasprite_be.member.repository.MemberRepository;
import org.olaz.instasprite_be.global.error.ErrorResponse.FieldError;
import org.olaz.instasprite_be.global.error.exception.EntityNotFoundException;
import org.olaz.instasprite_be.global.error.exception.InvalidInputException;
import org.olaz.instasprite_be.global.event.PostCreatedEvent;
import org.olaz.instasprite_be.global.event.PostDeletedEvent;
import org.olaz.instasprite_be.global.event.PostMentionedEvent;
import org.olaz.instasprite_be.global.util.AuthUtil;
import org.olaz.instasprite_be.global.util.CacheKey;
import org.olaz.instasprite_be.global.util.StringExtractUtil;
import org.olaz.instasprite_be.infra.messaging.EventPublisher;

@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class PostService {

	private final AuthUtil authUtil;
	private final PostRepository postRepository;
	private final MemberRepository memberRepository;
	private final PostLikeService postLikeService;
	private final PostImageService postImageService;
	private final BookmarkService bookmarkService;
	private final CommentService commentService;
	private final StringExtractUtil stringExtractUtil;
	private final EventPublisher eventPublisher;
	private final org.olaz.instasprite_be.hashtag.service.HashtagService hashtagService;

	@Transactional
	@CacheEvict(value = CacheKey.PUBLIC_FEED, allEntries = true)
	public PostUploadResponse upload(PostUploadRequest request) {
		final List<MultipartFile> postImages = request.getPostImages();
		final List<String> altTexts = request.getAltTexts();
		validateParameters(postImages, altTexts);
		final List<String> normalizedAltTexts = normalizeAltTexts(postImages, altTexts);

		final Member loginMember = authUtil.getLoginMember();
		if (!loginMember.isEmailVerified()) {
			throw new EmailNotVerifiedException();
		}
		final Post post = Post.builder()
			.content(request.getContent())
			.member(loginMember)
			.commentFlag(request.isCommentFlag())
			.build();

		postRepository.save(post);
		postImageService.saveAll(post, postImages, normalizedAltTexts);

		eventPublisher.publish(new PostCreatedEvent(post.getId(), loginMember.getId(), post.getContent(), request.getHashtags()));
		
		final List<String> mentionedUsernames = stringExtractUtil.extractMentions(post.getContent());
		if (!mentionedUsernames.isEmpty()) {
			final List<String> existentUsernames = memberRepository.findAllByUsernameIn(mentionedUsernames).stream()
				.map(Member::getUsername)
				.toList();
			if (!existentUsernames.isEmpty()) {
				eventPublisher.publish(new PostMentionedEvent(
					post.getId(), loginMember.getId(), existentUsernames));
			}
		}

		return new PostUploadResponse(post.getId());
	}

	@Transactional
	public void edit(Long postId, org.olaz.instasprite_be.feed.dto.PostEditRequest request) {
		final Member loginMember = authUtil.getLoginMember();
		final Post post = getPostWithMember(postId);

		if (!post.getMember().getId().equals(loginMember.getId())) {
			throw new org.olaz.instasprite_be.feed.exception.CantEditPostException();
		}

		List<String> oldHashtags = hashtagService.getHashtagsByPostId(postId);
		post.update(request.getContent(), request.isCommentFlag());
		eventPublisher.publish(new org.olaz.instasprite_be.global.event.PostEditedEvent(postId, oldHashtags, request.getHashtags()));
	}

	@Transactional
	@CacheEvict(value = CacheKey.PUBLIC_FEED, allEntries = true)
	public void delete(Long postId) {
		final Member loginMember = authUtil.getLoginMember();
		final Post post = getPostWithMember(postId);

		if (!post.getMember().getId().equals(loginMember.getId())) {
			throw new CantDeletePostException();
		}

		final String postContent = post.getContent();
		final List<String> oldHashtags = hashtagService.getHashtagsByPostId(postId);
		postLikeService.deleteAll(post);
		bookmarkService.deleteAll(post);
		postImageService.deleteAll(post);
		commentService.deleteAllInPost(post);
		postRepository.delete(post);

		eventPublisher.publish(new PostDeletedEvent(postId, loginMember.getId(), postContent, oldHashtags));
	}

	private void validateParameters(List<MultipartFile> postImages, List<String> altTexts) {
		final List<FieldError> errors = new ArrayList<>();

		if (altTexts != null && !altTexts.isEmpty() && postImages.size() != altTexts.size()) {
			errors.add(new FieldError("postImages.size" + ", " + "altTexts.size",
				postImages.size() + ", " + altTexts.size(),
				POST_IMAGES_AND_ALT_TEXTS_MISMATCH.getMessage()));
		}

		final long MAX_IMAGE_SIZE_BYTES = 5 * 1024 * 1024;
		final List<String> ALLOWED_CONTENT_TYPES = List.of("image/jpeg", "image/png", "image/webp");

		for (int i = 0; i < postImages.size(); i++) {
			MultipartFile file = postImages.get(i);
			if (file == null || file.isEmpty()) {
				errors.add(new FieldError("postImages[" + i + "]", "null/empty", "Image cannot be empty"));
				continue;
			}
			if (file.getSize() > MAX_IMAGE_SIZE_BYTES) {
				errors.add(new FieldError("postImages[" + i + "]", String.valueOf(file.getSize()), "Image size cannot exceed 5MB"));
			}
			String contentType = file.getContentType();
			if (contentType == null || !ALLOWED_CONTENT_TYPES.contains(contentType.toLowerCase())) {
				errors.add(new FieldError("postImages[" + i + "]", contentType, "Unsupported image type"));
			}
		}

		if (!errors.isEmpty()) {
			throw new InvalidInputException(errors);
		}
	}

	private List<String> normalizeAltTexts(List<MultipartFile> postImages, List<String> altTexts) {
		final List<String> normalizedAltTexts = new ArrayList<>();

		if (altTexts == null || altTexts.isEmpty()) {
			for (int i = 0; i < postImages.size(); i++) {
				normalizedAltTexts.add(null);
			}
			return normalizedAltTexts;
		}

		if (altTexts.size() != postImages.size()) {
			for (int i = 0; i < postImages.size(); i++) {
				normalizedAltTexts.add(i < altTexts.size() ? altTexts.get(i) : null);
			}
			return normalizedAltTexts;
		}

		normalizedAltTexts.addAll(altTexts);
		return normalizedAltTexts;
	}

	private Post getPostWithMember(Long postId) {
		return postRepository.findWithMemberById(postId)
			.orElseThrow(() -> new EntityNotFoundException(POST_NOT_FOUND));
	}
}
