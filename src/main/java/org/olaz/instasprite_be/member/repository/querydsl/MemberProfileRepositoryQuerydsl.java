package org.olaz.instasprite_be.member.repository.querydsl;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import org.olaz.instasprite_be.member.dto.MemberDto;
import org.olaz.instasprite_be.member.dto.MiniProfileResponse;
import org.olaz.instasprite_be.member.dto.UserProfileResponse;

public interface MemberProfileRepositoryQuerydsl {

	UserProfileResponse findUserProfileByLoginMemberIdAndTargetUsername(Long loginMemberId, String username);

	MiniProfileResponse findMiniProfileByLoginMemberIdAndTargetUsername(Long loginMemberId, String username);

}
