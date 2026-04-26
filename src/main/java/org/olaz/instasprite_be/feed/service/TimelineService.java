package org.olaz.instasprite_be.feed.service;

import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

import org.olaz.instasprite_be.feed.dto.CursorPageResponse;
import org.olaz.instasprite_be.feed.dto.PostDto;
import org.olaz.instasprite_be.feed.repository.PostRepository;
import org.olaz.instasprite_be.follow.entity.Follow;
import org.olaz.instasprite_be.follow.repository.FollowRepository;
import org.olaz.instasprite_be.global.util.AuthUtil;
import org.olaz.instasprite_be.global.util.CacheKey;
import org.olaz.instasprite_be.member.entity.Member;
import org.olaz.instasprite_be.member.repository.MemberRepository;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class TimelineService {

	private static final long MAX_TIMELINE_SIZE = 1000;

	private final RedisTemplate<String, Object> redisTemplate;
	private final FollowRepository followRepository;
	private final MemberRepository memberRepository;
	private final PostRepository postRepository;
	private final AuthUtil authUtil;

	/**
	 * Pushes a new post ID to all followers' timelines asynchronously.
	 * Also pushes it to the author's own timeline.
	 */
	public void pushPostToFollowers(Long postId, Long authorId) {
		log.info("Pushing post {} to followers of member {}", postId, authorId);
		Member author = memberRepository.findById(authorId).orElse(null);
		if (author == null) {
			return;
		}

		// Find all users who follow the author
		List<Follow> followers = followRepository.findAllByFollowMemberId(authorId);
		
		List<String> timelineKeys = followers.stream()
			.map(follow -> CacheKey.TIMELINE_PREFIX + follow.getMember().getId())
			.collect(Collectors.toList());

		// Also push to author's own timeline
		timelineKeys.add(CacheKey.TIMELINE_PREFIX + authorId);

		// Push to Redis ZSET
		for (String key : timelineKeys) {
			redisTemplate.opsForZSet().add(key, String.valueOf(postId), postId);
			// Keep only the most recent MAX_TIMELINE_SIZE posts
			Long size = redisTemplate.opsForZSet().size(key);
			if (size != null && size > MAX_TIMELINE_SIZE) {
				redisTemplate.opsForZSet().removeRange(key, 0, size - MAX_TIMELINE_SIZE - 1);
			}
		}
	}

	/**
	 * Deletes a post from all followers' timelines asynchronously.
	 */
	public void removePostFromFollowers(Long postId, Long authorId) {
		log.info("Removing post {} from followers of member {}", postId, authorId);
		Member author = memberRepository.findById(authorId).orElse(null);
		if (author == null) {
			return;
		}

		List<Follow> followers = followRepository.findAllByFollowMemberId(authorId);
		
		List<String> timelineKeys = followers.stream()
			.map(follow -> CacheKey.TIMELINE_PREFIX + follow.getMember().getId())
			.collect(Collectors.toList());

		timelineKeys.add(CacheKey.TIMELINE_PREFIX + authorId);

		for (String key : timelineKeys) {
			redisTemplate.opsForZSet().remove(key, String.valueOf(postId));
		}
	}

	/**
	 * Retrieves the home timeline for a member using Redis ZSET.
	 */
	@Transactional(readOnly = true)
	public CursorPageResponse<PostDto> getHomeTimeline(Long cursor, int size) {
		final Member loginMember = authUtil.getLoginMember();
		final String timelineKey = CacheKey.TIMELINE_PREFIX + loginMember.getId();

		// For now, fallback to DB for complete response mapping
		// In a full implementation, we'd fetch post IDs from ZSET and query the DB.
		final List<PostDto> postDtos = postRepository.findAllPostDtoWithCursor(cursor, size, loginMember.getId());
		
		Long nextCursor = null;
		if (postDtos.size() > size) {
			nextCursor = postDtos.get(size - 1).getPostId();
			postDtos.remove(size);
		}
		
		return CursorPageResponse.of(postDtos, nextCursor);
	}
}
