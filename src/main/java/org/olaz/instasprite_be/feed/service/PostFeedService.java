package org.olaz.instasprite_be.feed.service;

import static org.olaz.instasprite_be.global.error.ErrorCode.*;
import static org.olaz.instasprite_be.global.util.ConstantUtils.*;
import static java.util.stream.Collectors.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;

import org.olaz.instasprite_be.feed.dto.CommentDto;
import org.olaz.instasprite_be.feed.dto.CursorPageResponse;
import org.olaz.instasprite_be.feed.dto.PostDto;
import org.olaz.instasprite_be.feed.dto.PostImageDto;
import org.olaz.instasprite_be.feed.dto.PostLikeDto;
import org.olaz.instasprite_be.feed.repository.PostImageRepository;
import org.olaz.instasprite_be.feed.repository.PostLikeRepository;
import org.olaz.instasprite_be.feed.repository.PostRepository;
import org.olaz.instasprite_be.member.dto.MemberDto;
import org.olaz.instasprite_be.member.entity.Member;
import org.olaz.instasprite_be.member.repository.MemberRepository;
import org.olaz.instasprite_be.global.error.exception.EntityNotFoundException;
import org.olaz.instasprite_be.global.util.AuthUtil;
import org.olaz.instasprite_be.global.util.CacheKey;
import org.olaz.instasprite_be.global.util.StringExtractUtil;
import org.olaz.instasprite_be.hashtag.service.HashtagService;

@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class PostFeedService {

	private final AuthUtil authUtil;
	private final PostRepository postRepository;
	private final PostImageRepository postImageRepository;
	private final PostLikeRepository postLikeRepository;
	private final MemberRepository memberRepository;
	private final CommentService commentService;
	private final StringExtractUtil stringExtractUtil;
	private final HashtagService hashtagService;

	public Page<PostDto> getPostDtoPageForFollowedUsers(int size, int page) {
		final Member loginMember = authUtil.getLoginMember();
		final Pageable pageable = PageRequest.of(page, size);
		final Page<PostDto> postDtoPage = postRepository.findPostDtoPageOfFollowingMembersOrHashtagsByMemberId(
			loginMember.getId(), pageable);
		setContents(loginMember, postDtoPage.getContent());
		return postDtoPage;
	}

	public Page<PostDto> getPostDtoPageForAllUsers(int size, int page) {
		final Member loginMember = authUtil.getLoginMember();
		final Pageable pageable = PageRequest.of(page, size);
		final Page<PostDto> postDtoPage = postRepository.findAllPostDtoPage(pageable, loginMember.getId());
		setContents(loginMember, postDtoPage.getContent());
		return postDtoPage;
	}

	public Page<PostDto> getPostDtoPageForAllUsersWithoutLogin(int size, int page) {
		final Pageable pageable = PageRequest.of(page, size);
		final Page<PostDto> postDtoPage = postRepository.findAllPostDtoPageWithoutLogin(pageable);
		setContentWithoutLogins(postDtoPage.getContent());
		return postDtoPage;
	}

	public CursorPageResponse<PostDto> getPostDtoWithCursor(Long cursor, int size) {
		final Member loginMember = authUtil.getLoginMember();
		final List<PostDto> postDtos = postRepository.findAllPostDtoWithCursor(cursor, size, loginMember.getId());
		
		Long nextCursor = null;
		if (postDtos.size() > size) {
			nextCursor = postDtos.get(size - 1).getPostId();
			postDtos.remove(size);
		}
		
		setContents(loginMember, postDtos);
		return CursorPageResponse.of(postDtos, nextCursor);
	}

	public CursorPageResponse<PostDto> getFollowedPostDtoWithCursor(Long cursor, int size) {
		final Member loginMember = authUtil.getLoginMember();
		final List<PostDto> postDtos = postRepository.findFollowedPostDtoWithCursor(cursor, size, loginMember.getId());

		Long nextCursor = null;
		if (postDtos.size() > size) {
			nextCursor = postDtos.get(size - 1).getPostId();
			postDtos.remove(size);
		}

		setContents(loginMember, postDtos);
		return CursorPageResponse.of(postDtos, nextCursor);
	}

	@Cacheable(value = CacheKey.PUBLIC_FEED, key = "#cursor == null ? 'null:' + #size : #cursor + ':' + #size")
	public CursorPageResponse<PostDto> getPostDtoWithoutLoginWithCursor(Long cursor, int size) {
		final List<PostDto> postDtos = postRepository.findAllPostDtoWithoutLoginWithCursor(cursor, size);
		
		Long nextCursor = null;
		if (postDtos.size() > size) {
			nextCursor = postDtos.get(size - 1).getPostId();
			postDtos.remove(size);
		}
		
		setContentWithoutLogins(postDtos);
		return CursorPageResponse.of(postDtos, nextCursor);
	}

	public Page<PostDto> searchPostsByContent(String query, int page, int size) {
		final Member loginMember = authUtil.getLoginMember();
		final Pageable pageable = PageRequest.of(page, size, Sort.Direction.DESC, "id");
		final Page<PostDto> postPage = postRepository.searchPostDtoByContentContains(query, pageable, loginMember.getId());
		setContents(loginMember, postPage.getContent());
		return postPage;
	}

	public PostDto getPostDto(Long postId) {
		final Member loginMember = authUtil.getLoginMember();
		final PostDto postDto = postRepository.findPostDtoByPostIdAndMemberId(postId, loginMember.getId())
			.orElseThrow(() -> new EntityNotFoundException(POST_NOT_FOUND));
		setContent(loginMember, postDto);
		return postDto;
	}

	public PostDto getPostDtoWithoutLogin(Long postId) {
		final PostDto postDto = postRepository.findPostDtoWithoutLoginByPostId(postId)
			.orElseThrow(() -> new EntityNotFoundException(POST_NOT_FOUND));
		setContentWithoutLogin(postDto);
		return postDto;
	}

	public PostDto getMostLikedPostDto() {
		final PostDto postDto = postRepository.findMostLikedPostDto()
			.orElseThrow(() -> new EntityNotFoundException(POST_NOT_FOUND));
		setContentWithoutLogin(postDto);
		return postDto;
	}

	public List<PostDto> getTrendingPosts(int limit) {
		final List<PostDto> postDtos = postRepository.findTopPostDtosByLikeCount(limit);
		setContentWithoutLogins(postDtos);
		return postDtos;
	}

	public Page<PostDto> getPostsByHashtag(String tagName, int page, int size) {
		if (tagName == null || tagName.isBlank()) {
			return getPostDtoPageForAllUsers(size, page);
		}
		final List<Long> postIds = hashtagService.getPostIdsByHashtag(tagName, page, size);
		if (postIds.isEmpty()) {
			return new PageImpl<>(new ArrayList<>());
		}
		final Member loginMember = authUtil.getLoginMember();
		final Pageable pageable = PageRequest.of(0, size, Sort.Direction.DESC, "id");
		final Page<PostDto> postDtoPage = postRepository.findPostDtoPageByMemberIdAndPostIdIn(pageable,
			loginMember.getId(), postIds);
		setContents(loginMember, postDtoPage.getContent());
		return postDtoPage;
	}

	public Page<PostDto> getPostsByHashtagWithoutLogin(String tagName, int page, int size) {
		if (tagName == null || tagName.isBlank()) {
			return getPostDtoPageForAllUsersWithoutLogin(size, page);
		}
		final List<Long> postIds = hashtagService.getPostIdsByHashtag(tagName, page, size);
		if (postIds.isEmpty()) {
			return new PageImpl<>(new ArrayList<>());
		}
		final Pageable pageable = PageRequest.of(0, size, Sort.Direction.DESC, "id");
		final Page<PostDto> postDtoPage = postRepository.findPostDtoPageWithoutLoginByPostIdIn(pageable, postIds);
		setContentWithoutLogins(postDtoPage.getContent());
		return postDtoPage;
	}

	// --- Private content-enrichment helpers ---

	private void setContents(Member loginMember, List<PostDto> postDtos) {
		final List<Long> postIds = postDtos.stream()
			.map(PostDto::getPostId)
			.collect(toList());

		setPostImages(postDtos, postIds);
		setFollowingMemberUsernameLikedPost(loginMember, postDtos, postIds);
		setMentionAndHashtagList(postDtos);
	}

	private void setContent(Member loginMember, PostDto postDto) {
		setPostImages(List.of(postDto), List.of(postDto.getPostId()));
		setFollowingMemberUsernameLikedPost(loginMember, List.of(postDto), List.of(postDto.getPostId()));
		setComments(postDto);
		setMentionAndHashtagList(postDto);
	}

	private void setContentWithoutLogin(PostDto postDto) {
		setPostImages(List.of(postDto), List.of(postDto.getPostId()));
		setComments(postDto);
		postDto.setPostLikesCount(0);
	}

	private void setContentWithoutLogins(List<PostDto> postDtos) {
		final List<Long> postIds = postDtos.stream()
			.map(PostDto::getPostId)
			.toList();

		setPostImages(postDtos, postIds);
		setMentionAndHashtagList(postDtos);
	}

	private void setMentionAndHashtagList(PostDto postDto) {
		setMentionAndHashtagList(List.of(postDto));
	}

	private void setMentionAndHashtagList(List<PostDto> postDtos) {
		final List<String> mentionedUsernames = new ArrayList<>();
		postDtos.forEach(postDto -> mentionedUsernames.addAll(
			stringExtractUtil.extractMentionsWithExceptList(postDto.getPostContent(), mentionedUsernames)));
		final List<String> existentUsernames = memberRepository.findAllByUsernameIn(mentionedUsernames).stream()
			.map(Member::getUsername)
			.toList();

		postDtos.forEach(postDto -> {
			final List<String> mentionsOfContent = stringExtractUtil.extractMentions(postDto.getPostContent()).stream()
				.filter(existentUsernames::contains)
				.collect(toList());
			postDto.setMentionsOfContent(mentionsOfContent);
		});

		final List<Long> postIds = postDtos.stream().map(PostDto::getPostId).toList();
		final Map<Long, List<String>> hashtagsMap = hashtagService.getHashtagsMapByPostIds(postIds);
		postDtos.forEach(postDto -> {
			postDto.setHashtags(hashtagsMap.getOrDefault(postDto.getPostId(), new ArrayList<>()));
		});
	}

	private void setPostImages(List<PostDto> postDtos, List<Long> postIds) {
		final List<PostImageDto> postImageDtos = postImageRepository.findAllPostImageDtoByPostIdIn(postIds);

		final Map<Long, List<PostImageDto>> postDtoMap = postImageDtos.stream()
			.collect(groupingBy(PostImageDto::getPostId));
		postDtos.forEach(p -> p.setPostImages(postDtoMap.get(p.getPostId())));
	}

	private void setFollowingMemberUsernameLikedPost(Member member, List<PostDto> postDtos, List<Long> postIds) {
		final Map<Long, List<PostLikeDto>> postLikeDtoMap =
			postLikeRepository.findAllPostLikeDtoOfFollowingsByMemberIdAndPostIdIn(member.getId(), postIds)
				.stream()
				.collect(groupingBy(PostLikeDto::getPostId));
		postDtos.forEach(postDto ->
			postDto.setFollowingMemberUsernameLikedPost(postLikeDtoMap.containsKey(postDto.getPostId())
				? postLikeDtoMap.get(postDto.getPostId()).get(ANY_INDEX).getUsername() : EMPTY));
	}

	private void setComments(PostDto postDto) {
		final List<CommentDto> commentDtos = commentService.getCommentDtoPageWithoutLogin(postDto.getPostId(),
			BASE_PAGE_NUMBER).getContent();
		commentService.setMentionAndHashtagList(commentDtos);
		postDto.setRecentComments(commentDtos);
	}
}
