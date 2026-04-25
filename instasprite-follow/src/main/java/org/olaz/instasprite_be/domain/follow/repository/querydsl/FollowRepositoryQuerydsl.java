package org.olaz.instasprite_be.domain.follow.repository.querydsl;

import java.util.List;
import java.util.Map;

import org.olaz.instasprite_be.domain.follow.dto.FollowDto;
import org.olaz.instasprite_be.domain.follow.dto.FollowerDto;
import org.olaz.instasprite_be.domain.follow.entity.Follow;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface FollowRepositoryQuerydsl {

	Page<FollowerDto> findFollowings(Long loginId, Long memberId, Pageable pageable);

	Page<FollowerDto> findFollowers(Long loginId, Long memberId, Pageable pageable);

	Map<String, List<FollowDto>> findFollowingMemberFollowMap(Long loginId, List<String> usernames);

	List<FollowDto> findFollowingMemberFollowList(Long loginId, String username);

	List<Follow> findFollows(Long memberId, List<Long> agentIds);

}
