package org.olaz.instasprite_be.follow.service;

import static org.olaz.instasprite_be.global.error.ErrorCode.*;

import java.util.List;

import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.cache.annotation.Caching;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.olaz.instasprite_be.follow.dto.FollowerDto;
import org.olaz.instasprite_be.follow.entity.Follow;
import org.olaz.instasprite_be.follow.exception.FollowMyselfFailException;
import org.olaz.instasprite_be.follow.exception.FollowerDeleteFailException;
import org.olaz.instasprite_be.follow.exception.UnfollowFailException;
import org.olaz.instasprite_be.follow.exception.UnfollowMyselfFailException;
import org.olaz.instasprite_be.follow.repository.FollowRepository;
import org.olaz.instasprite_be.member.entity.Member;
import org.olaz.instasprite_be.member.repository.MemberRepository;
import org.olaz.instasprite_be.global.error.ErrorCode;
import org.olaz.instasprite_be.global.error.exception.EntityAlreadyExistException;
import org.olaz.instasprite_be.global.error.exception.EntityNotFoundException;
import org.olaz.instasprite_be.global.event.UserFollowedEvent;
import org.olaz.instasprite_be.global.util.AuthUtil;
import org.olaz.instasprite_be.global.util.CacheKey;
import org.olaz.instasprite_be.infra.messaging.EventPublisher;

@Slf4j
@Service
@RequiredArgsConstructor
public class FollowService {

	private final FollowRepository followRepository;
	private final MemberRepository memberRepository;
	private final AuthUtil authUtil;
	private final EventPublisher eventPublisher;

	@Transactional
	@Caching(evict = {
		@CacheEvict(value = CacheKey.FOLLOW_COUNTS, key = "T(org.springframework.security.core.context.SecurityContextHolder).getContext().getAuthentication().getName() + ':followings'"),
		@CacheEvict(value = CacheKey.FOLLOW_COUNTS, key = "#followMemberUsername + ':followers'")
	})
	public boolean follow(String followMemberUsername) {
		final Long memberId = authUtil.getLoginMemberId();
		final Member member = memberRepository.findById(memberId)
			.orElseThrow(() -> new EntityNotFoundException(MEMBER_NOT_FOUND));
		final Member followMember = memberRepository.findByUsername(followMemberUsername)
			.orElseThrow(() -> new EntityNotFoundException(MEMBER_NOT_FOUND));

		if (member.getId().equals(followMember.getId())) {
			throw new FollowMyselfFailException();
		}
		if (followRepository.existsByMemberIdAndFollowMemberId(member.getId(), followMember.getId())) {
			throw new EntityAlreadyExistException(ErrorCode.FOLLOW_ALREADY_EXIST);
		}

		final Follow follow = new Follow(member, followMember);
		followRepository.save(follow);

		eventPublisher.publish(new UserFollowedEvent(follow.getId(), member.getId(), followMember.getId()));

		return true;
	}

	@Transactional
	@Caching(evict = {
		@CacheEvict(value = CacheKey.FOLLOW_COUNTS, key = "T(org.springframework.security.core.context.SecurityContextHolder).getContext().getAuthentication().getName() + ':followings'"),
		@CacheEvict(value = CacheKey.FOLLOW_COUNTS, key = "#followMemberUsername + ':followers'")
	})
	public boolean unfollow(String followMemberUsername) {
		final Long memberId = authUtil.getLoginMemberId();
		final Member followMember = memberRepository.findByUsername(followMemberUsername)
			.orElseThrow(() -> new EntityNotFoundException(MEMBER_NOT_FOUND));
		if (memberId.equals(followMember.getId())) {
			throw new UnfollowMyselfFailException();
		}
		final Follow follow = followRepository
			.findByMemberIdAndFollowMemberId(memberId, followMember.getId())
			.orElseThrow(UnfollowFailException::new);
		followRepository.delete(follow);

		return true;
	}

	@Transactional
	@Caching(evict = {
		@CacheEvict(value = CacheKey.FOLLOW_COUNTS, key = "T(org.springframework.security.core.context.SecurityContextHolder).getContext().getAuthentication().getName() + ':followers'"),
		@CacheEvict(value = CacheKey.FOLLOW_COUNTS, key = "#followMemberUsername + ':followings'")
	})
	public boolean deleteFollower(String followMemberUsername) {
		final Long memberId = authUtil.getLoginMemberId();
		final Member followMember = memberRepository.findByUsername(followMemberUsername)
			.orElseThrow(() -> new EntityNotFoundException(MEMBER_NOT_FOUND));
		if (memberId.equals(followMember.getId())) {
			throw new FollowerDeleteFailException();
		}
		final Follow follow = followRepository
			.findByMemberIdAndFollowMemberId(followMember.getId(), memberId)
			.orElseThrow(FollowerDeleteFailException::new);
		followRepository.delete(follow);
		return true;
	}

	@Transactional(readOnly = true)
	public Page<FollowerDto> getFollowings(String memberUsername, Pageable pageable) {
		final Long memberId = authUtil.getLoginMemberId();

		final Member toMember = memberRepository.findByUsername(memberUsername)
			.orElseThrow(() -> new EntityNotFoundException(MEMBER_NOT_FOUND));

		return followRepository.findFollowings(memberId, toMember.getId(), pageable);
	}

	@Transactional(readOnly = true)
	public Page<FollowerDto> getFollowers(String memberUsername, Pageable pageable) {
		final Long memberId = authUtil.getLoginMemberId();

		final Member toMember = memberRepository.findByUsername(memberUsername)
			.orElseThrow(() -> new EntityNotFoundException(MEMBER_NOT_FOUND));

		return followRepository.findFollowers(memberId, toMember.getId(), pageable);
	}

	@Transactional(readOnly = true)
	public List<Follow> getFollowings(Member member) {
		return followRepository.findAllByMember(member);
	}

	@Transactional(readOnly = true)
	@Cacheable(value = CacheKey.FOLLOW_COUNTS, key = "#memberUsername + ':followings'")
	public long countFollowings(String memberUsername) {
		final Member member = memberRepository.findByUsername(memberUsername)
			.orElseThrow(() -> new EntityNotFoundException(MEMBER_NOT_FOUND));
		return followRepository.countByMemberId(member.getId());
	}

	@Transactional(readOnly = true)
	@Cacheable(value = CacheKey.FOLLOW_COUNTS, key = "#memberUsername + ':followers'")
	public long countFollowers(String memberUsername) {
		final Member member = memberRepository.findByUsername(memberUsername)
			.orElseThrow(() -> new EntityNotFoundException(MEMBER_NOT_FOUND));
		return followRepository.countByFollowMemberId(member.getId());
	}

}
