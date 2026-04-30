package org.olaz.instasprite_be.feed.service;

import static org.olaz.instasprite_be.global.error.ErrorCode.*;
import static java.util.stream.Collectors.*;

import java.util.List;
import java.util.Set;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;

import org.olaz.instasprite_be.feed.entity.Post;
import org.olaz.instasprite_be.feed.entity.PostLike;
import org.olaz.instasprite_be.feed.repository.PostLikeRepository;
import org.olaz.instasprite_be.feed.repository.PostRepository;
import org.olaz.instasprite_be.follow.entity.Follow;
import org.olaz.instasprite_be.follow.service.FollowService;
import org.olaz.instasprite_be.member.dto.LikeMemberDto;
import org.olaz.instasprite_be.member.dto.MemberDto;
import org.olaz.instasprite_be.member.entity.Member;
import org.olaz.instasprite_be.global.error.exception.EntityAlreadyExistException;
import org.olaz.instasprite_be.global.error.exception.EntityNotFoundException;
import org.olaz.instasprite_be.global.event.PostLikedEvent;
import org.olaz.instasprite_be.global.event.PostUnlikedEvent;
import org.olaz.instasprite_be.global.util.AuthUtil;
import org.olaz.instasprite_be.infra.messaging.EventPublisher;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PostLikeService {

	private final PostLikeRepository postLikeRepository;
	private final PostRepository postRepository;
	private final AuthUtil authUtil;
	private final FollowService followService;
	private final EventPublisher eventPublisher;

	@Transactional
	public void deleteAll(Post post) {
		final List<PostLike> postLikes = postLikeRepository.findAllByPost(post);
		postLikeRepository.deleteAllInBatch(postLikes);
	}

	public List<PostLike> getAllWithMember(Long postId) {
		return postLikeRepository.findAllWithMemberByPostId(postId);
	}

	@Transactional
	public void likePost(Long postId) {
		final Post post = getPostWithMember(postId);
		final Member loginMember = authUtil.getLoginMember();

		if (postLikeRepository.findByMemberAndPost(loginMember, post).isPresent()) {
			throw new EntityAlreadyExistException(POST_LIKE_ALREADY_EXIST);
		}

		postLikeRepository.save(new PostLike(loginMember, post));
		eventPublisher.publish(new PostLikedEvent(postId, post.getMember().getId(), loginMember.getId()));
	}

	@Transactional
	public void unlikePost(Long postId) {
		final Post post = getPostWithMember(postId);
		final Member loginMember = authUtil.getLoginMember();
		postLikeRepository.delete(getPostLike(loginMember, post));
		eventPublisher.publish(new PostUnlikedEvent(postId, post.getMember().getId(), loginMember.getId()));
	}

	public Page<LikeMemberDto> getPostLikeMembersDtoPage(Long postId, int page, int size) {
		final Post post = postRepository.findById(postId)
			.orElseThrow(() -> new EntityNotFoundException(POST_NOT_FOUND));
		final Member loginMember = authUtil.getLoginMember();
		final Pageable pageable = PageRequest.of(page, size);

		Page<LikeMemberDto> likeMemberDtoPage;
		if (post.getMember().equals(loginMember)) {
			likeMemberDtoPage = postLikeRepository.findPostLikeMembersDtoPageExceptMeByPostIdAndMemberId(pageable,
				postId, loginMember.getId());
		} else {
			likeMemberDtoPage = postLikeRepository.findPostLikeMembersDtoPageOfFollowingsByMemberIdAndPostId(pageable,
				loginMember.getId(), postId);
		}

		return likeMemberDtoPage;
	}

	/**
	 * Among the people who liked this post,
	 * count how many people the currently logged-in user is following.
	 */
	public int countOfFollowingsFromPostLikes(Long postId, Member loginMember) {
		final Set<Member> postLikeMembers = getAllWithMember(postId).stream()
			.map(PostLike::getMember)
			.collect(toSet());

		final List<Member> followings = followService.getFollowings(loginMember).stream()
			.map(Follow::getFollowMember)
			.toList();

		int count = 0;
		for (Member following : followings) {
			if (postLikeMembers.contains(following)) {
				count++;
			}
		}

		if (postLikeMembers.contains(loginMember)) {
			count++;
		}

		return count;
	}

	private Post getPostWithMember(Long postId) {
		return postRepository.findWithMemberById(postId)
			.orElseThrow(() -> new EntityNotFoundException(POST_NOT_FOUND));
	}

	private PostLike getPostLike(Member member, Post post) {
		return postLikeRepository.findByMemberAndPost(member, post)
			.orElseThrow(() -> new EntityNotFoundException(POST_LIKE_NOT_FOUND));
	}
}
