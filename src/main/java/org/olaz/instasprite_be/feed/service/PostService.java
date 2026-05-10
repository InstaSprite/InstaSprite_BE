package org.olaz.instasprite_be.feed.service;

import static org.olaz.instasprite_be.global.error.ErrorCode.*;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.springframework.cache.annotation.CacheEvict;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;

import org.olaz.instasprite_be.feed.dto.PostCommitRequest;
import org.olaz.instasprite_be.feed.dto.PostUploadInitRequest;
import org.olaz.instasprite_be.feed.dto.PostUploadInitResponse;
import org.olaz.instasprite_be.feed.dto.PostUploadResponse;
import org.olaz.instasprite_be.feed.entity.Post;
import org.olaz.instasprite_be.feed.entity.PostStatus;
import org.olaz.instasprite_be.feed.exception.CantDeletePostException;
import org.olaz.instasprite_be.feed.repository.PostRepository;
import org.olaz.instasprite_be.member.entity.Member;
import org.olaz.instasprite_be.member.exception.EmailNotVerifiedException;
import org.olaz.instasprite_be.member.repository.MemberRepository;
import org.olaz.instasprite_be.global.error.exception.BusinessException;
import org.olaz.instasprite_be.global.error.exception.EntityNotFoundException;
import org.olaz.instasprite_be.global.event.PostCreatedEvent;
import org.olaz.instasprite_be.global.event.PostDeletedEvent;
import org.olaz.instasprite_be.feed.dto.PostEditRequest;
import org.olaz.instasprite_be.feed.exception.CantEditPostException;
import org.olaz.instasprite_be.global.event.PostEditedEvent;
import org.olaz.instasprite_be.global.event.PostMentionedEvent;
import org.olaz.instasprite_be.global.util.AuthUtil;
import org.olaz.instasprite_be.global.util.CacheKey;
import org.olaz.instasprite_be.global.util.StringExtractUtil;
import org.olaz.instasprite_be.hashtag.service.HashtagService;
import org.olaz.instasprite_be.infra.messaging.EventPublisher;
import org.olaz.instasprite_be.infra.storage.StorageService;

@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class PostService {

	private static final Duration PRESIGNED_URL_EXPIRATION = Duration.ofMinutes(5);
	private static final List<String> ALLOWED_CONTENT_TYPES = List.of("image/jpeg", "image/png", "image/webp");

	private final AuthUtil authUtil;
	private final PostRepository postRepository;
	private final MemberRepository memberRepository;
	private final PostLikeService postLikeService;
	private final PostImageService postImageService;
	private final BookmarkService bookmarkService;
	private final CommentService commentService;
	private final StringExtractUtil stringExtractUtil;
	private final EventPublisher eventPublisher;
	private final HashtagService hashtagService;
	private final StorageService storageService;

	@Transactional
	public PostUploadInitResponse initUpload(PostUploadInitRequest request) {
		final Member loginMember = authUtil.getLoginMember();
		if (!loginMember.isEmailVerified()) {
			throw new EmailNotVerifiedException();
		}

		for (PostUploadInitRequest.FileInfo file : request.getFiles()) {
			if (!ALLOWED_CONTENT_TYPES.contains(file.getContentType().toLowerCase())) {
				throw new BusinessException(POST_CONTENT_TYPE_NOT_SUPPORTED);
			}
		}

		final Post post = Post.builder()
			.member(loginMember)
			.status(PostStatus.UPLOADING)
			.build();
		postRepository.save(post);

		List<PostUploadInitResponse.UploadTarget> uploads = new ArrayList<>();
		List<String> keys = new ArrayList<>();
		List<String> contentTypes = new ArrayList<>();
		List<Integer> widths = new ArrayList<>();
		List<Integer> heights = new ArrayList<>();
		List<String> dominantColors = new ArrayList<>();

		for (int i = 0; i < request.getFiles().size(); i++) {
			PostUploadInitRequest.FileInfo fileInfo = request.getFiles().get(i);
			String extension = fileInfo.getContentType().substring(fileInfo.getContentType().indexOf('/') + 1);
			String uuid = UUID.randomUUID().toString().replace("-", "").substring(0, 12);
			String key = "posts/" + post.getId() + "/" + uuid + "." + extension;
			String url = storageService.generatePresignedPutUrl(key, fileInfo.getContentType(), PRESIGNED_URL_EXPIRATION);

			keys.add(key);
			contentTypes.add(fileInfo.getContentType());
			widths.add(fileInfo.getWidth());
			heights.add(fileInfo.getHeight());
			dominantColors.add(fileInfo.getDominantColor());
			uploads.add(new PostUploadInitResponse.UploadTarget(key, url));
		}

		postImageService.saveAllFromKeys(post, keys, contentTypes, widths, heights, dominantColors, null);

		return new PostUploadInitResponse(post.getId(), uploads);
	}

	@Transactional
	@CacheEvict(value = CacheKey.PUBLIC_FEED, allEntries = true)
	public PostUploadResponse commitPost(PostCommitRequest request) {
		final Member loginMember = authUtil.getLoginMember();
		final Post post = getPostWithMember(request.getPostId());

		if (!post.getMember().getId().equals(loginMember.getId())) {
			throw new CantDeletePostException();
		}

		if (post.getStatus() != PostStatus.UPLOADING) {
			throw new BusinessException(POST_NOT_IN_UPLOADING_STATUS);
		}

		for (var postImage : post.getPostImages()) {
			String key = postImage.getImage().getImageUrl();
			if (!storageService.exists(key)) {
				throw new BusinessException(POST_UPLOAD_INCOMPLETE);
			}
		}

		post.publish(request.getContent(), request.getCommentFlag());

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
	public void edit(Long postId, PostEditRequest request) {
		final Member loginMember = authUtil.getLoginMember();
		final Post post = getPostWithMember(postId);

		if (!post.getMember().getId().equals(loginMember.getId())) {
			throw new CantEditPostException();
		}

		List<String> oldHashtags = hashtagService.getHashtagsByPostId(postId);
		post.update(request.getContent(), request.isCommentFlag());
		eventPublisher.publish(new PostEditedEvent(postId, oldHashtags, request.getHashtags()));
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

		hashtagService.unregisterHashtags(postId, oldHashtags);

		postLikeService.deleteAll(post);
		bookmarkService.deleteAll(post);
		postImageService.deleteAll(post);
		commentService.deleteAllInPost(post);
		postRepository.delete(post);

		eventPublisher.publish(new PostDeletedEvent(postId, loginMember.getId(), postContent, oldHashtags));
	}

	private Post getPostWithMember(Long postId) {
		return postRepository.findWithMemberById(postId)
			.orElseThrow(() -> new EntityNotFoundException(POST_NOT_FOUND));
	}
}
