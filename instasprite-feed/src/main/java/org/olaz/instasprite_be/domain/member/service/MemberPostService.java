package org.olaz.instasprite_be.domain.member.service;



import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;

import org.olaz.instasprite_be.domain.feed.dto.MemberPostDto;
import org.olaz.instasprite_be.domain.feed.dto.PostImageDto;
import org.olaz.instasprite_be.domain.feed.repository.PostImageRepository;
import org.olaz.instasprite_be.domain.feed.service.PostService;
import org.olaz.instasprite_be.domain.feed.entity.Post;
import org.olaz.instasprite_be.domain.feed.repository.PostRepository;
import org.olaz.instasprite_be.domain.follow.dto.FollowDto;
import org.olaz.instasprite_be.domain.follow.repository.FollowRepository;
import org.olaz.instasprite_be.domain.member.dto.MiniProfileResponse;
import org.olaz.instasprite_be.domain.member.dto.UserProfileResponse;
import org.olaz.instasprite_be.domain.feed.dto.MiniProfilePostDto;
import org.olaz.instasprite_be.domain.member.entity.Member;
import org.olaz.instasprite_be.domain.member.repository.MemberProfileRepository;
import org.olaz.instasprite_be.domain.member.repository.MemberRepository;
import org.olaz.instasprite_be.global.error.exception.EntityNotFoundException;
import org.olaz.instasprite_be.global.util.AuthUtil;

import static org.olaz.instasprite_be.global.error.ErrorCode.MEMBER_NOT_FOUND;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MemberPostService {

	private static final int MAX_PROFILE_FOLLOWING_MEMBER_FOLLOW_COUNT = 3;
	private static final int MAX_MINI_PROFILE_FOLLOWING_MEMBER_FOLLOW_COUNT = 1;

	private final AuthUtil authUtil;
	private final MemberRepository memberRepository;
	private final MemberProfileRepository memberProfileRepository;
	private final FollowRepository followRepository;
	private final PostRepository postRepository;
	private final PostImageRepository postImageRepository;
	private final PostService postService;

	public Page<MemberPostDto> getMemberPostDtoPageWithoutLogin(String username, int size, int page) {
		final Pageable pageable = PageRequest.of(page, size);
		final Page<MemberPostDto> posts = getMemberPostDtoPage(-1L, username, pageable);
		final List<MemberPostDto> content = posts.getContent();
		setMemberPostImageDtos(content);
		setPostLikesCount(null, content);
		return posts;
	}

	public Page<MemberPostDto> getMemberPostDtoPage(String username, int size, int page) {
		final Member loginMember = authUtil.getLoginMember();
		final Pageable pageable = PageRequest.of(page, size);
		final Page<MemberPostDto> posts = getMemberPostDtoPage(loginMember.getId(), username, pageable);
		final List<MemberPostDto> content = posts.getContent();
		setMemberPostImageDtos(content);
		setPostLikesCount(loginMember, content);
		return posts;
	}

	public Page<MemberPostDto> getMemberSavedPostPage(int size, int page) {
		final Member loginMember = authUtil.getLoginMember();
		final Pageable pageable = PageRequest.of(page, size);
		final Page<MemberPostDto> posts = memberProfileRepository.findMemberSavedPostDtoPageByLoginMemberId(
			loginMember.getId(), pageable);
		final List<MemberPostDto> content = posts.getContent();
		setMemberPostImageDtos(content);
		setPostLikesCount(loginMember, content);
		return posts;
	}

	public UserProfileResponse getUserProfile(String username) {
		final Long memberId = authUtil.getLoginMemberId();
		return getUserProfile(username, memberId);
	}

	public UserProfileResponse getUserProfileWithoutLogin(String username) {
		return getUserProfile(username, -1L);
	}

	public MiniProfileResponse getMiniProfile(String username) {
		final Long memberId = authUtil.getLoginMemberId();

		final Member member = memberRepository.findByUsername(username)
			.orElseThrow(() -> new EntityNotFoundException(MEMBER_NOT_FOUND));

		final MiniProfileResponse result = memberProfileRepository.findMiniProfileByLoginMemberIdAndTargetUsername(memberId, member.getUsername());
		final List<FollowDto> followDtos = followRepository.findFollowingMemberFollowList(memberId, username);

		result.setFollowingMemberFollow(followDtos, MAX_MINI_PROFILE_FOLLOWING_MEMBER_FOLLOW_COUNT);
		setMemberPostImages(result, member.getId());
		return result;
	}

//	public Page<MemberPostDto> getMemberTaggedPostDtoPage(String username, int size, int page) {
//		final Member loginMember = authUtil.getLoginMember();
//		final Member member = memberRepository.findByUsername(username)
//			.orElseThrow(() -> new EntityNotFoundException(MEMBER_NOT_FOUND));
//
////		if (blockRepository.isBlockingOrIsBlocked(loginMember.getId(), member.getId())) {
////			return Page.empty();
////		}
//
//		final Pageable pageable = PageRequest.of(page, size);
//		final Page<MemberPostDto> posts = memberRepository.findMemberTaggedPostDtoPageByLoginMemberIdAndTargetUsername(
//			loginMember.getId(), username,
//			pageable);
//		final List<MemberPostDto> content = posts.getContent();
//		setMemberPostImageDtos(content);
//		setPostLikesCount(loginMember, content);
//		return posts;
//	}

	private Page<MemberPostDto> getMemberPostDtoPage(Long memberId, String username, Pageable pageable) {
		final Member member = memberRepository.findByUsername(username)
			.orElseThrow(() -> new EntityNotFoundException(MEMBER_NOT_FOUND));

//		if (blockRepository.isBlockingOrIsBlocked(memberId, member.getId())) {
//			return Page.empty();
//		}

		return memberProfileRepository.findMemberPostDtoPageByLoginMemberIdAndTargetUsername(memberId, username, pageable);
	}

	private void setPostLikesCount(Member loginMember, List<MemberPostDto> content) {
		content.forEach(post -> {
			if (loginMember != null && !post.getMember().getId().equals(loginMember.getId())) {
				final int count = postService.countOfFollowingsFromPostLikes(post.getPostId(), loginMember);
				post.setPostLikesCount(count);
			} else if (post.isPostLikeFlag()) {
				post.setPostLikesCount(post.getPostLikesCount() + 1);
			}
		});
	}

	private void setMemberPostImageDtos(List<MemberPostDto> memberPostDtos) {
		if (memberPostDtos.isEmpty()) return;
		final List<Long> postIds = memberPostDtos.stream()
			.map(MemberPostDto::getPostId)
			.collect(Collectors.toList());

		final List<PostImageDto> postImageDtos = postImageRepository.findAllPostImageDtoByPostIdIn(postIds);

		final Map<Long, List<PostImageDto>> postDTOMap = postImageDtos.stream()
			.collect(Collectors.groupingBy(PostImageDto::getPostId));

		memberPostDtos.forEach(p -> {
			if(postDTOMap.containsKey(p.getPostId())) {
				p.setPostImage(postDTOMap.get(p.getPostId()).get(0));
			}
		});
	}

	private UserProfileResponse getUserProfile(String username, Long memberId) {
		final Member member = memberRepository.findByUsername(username)
			.orElseThrow(() -> new EntityNotFoundException(MEMBER_NOT_FOUND));

		final UserProfileResponse result = memberProfileRepository.findUserProfileByLoginMemberIdAndTargetUsername(memberId, member.getUsername());
		final List<FollowDto> followDtos = followRepository.findFollowingMemberFollowList(memberId, username);

		result.setFollowingMemberFollow(followDtos, MAX_PROFILE_FOLLOWING_MEMBER_FOLLOW_COUNT);

		return result;
	}

	private void setMemberPostImages(MiniProfileResponse miniProfileResponse, Long memberId) {
		final List<Post> posts = postRepository.findTop3ByMemberIdOrderByIdDesc(memberId);
		final List<Long> postIds = posts.stream()
			.map(Post::getId)
			.collect(Collectors.toList());
		if (postIds.isEmpty()) {
			miniProfileResponse.setMemberPosts(new ArrayList<>());
			return;
		}
		final List<PostImageDto> postImages = postImageRepository.findAllPostImageDtoByPostIdIn(postIds);

		final Map<Long, List<PostImageDto>> postDTOMap = postImages.stream()
			.collect(Collectors.groupingBy(PostImageDto::getPostId));

		final List<MiniProfilePostDto> results = new ArrayList<>();
		postDTOMap.forEach((id, p) -> results.add(
			MiniProfilePostDto.builder()
				.postId(id)
				.postImageUrl(p.get(0).getPostImageUrl())
				.build()));

		miniProfileResponse.setMemberPosts(results);
	}

}
