package org.olaz.instasprite_be.domain.member.repository;

import org.olaz.instasprite_be.domain.member.entity.Member;
import org.olaz.instasprite_be.domain.member.repository.querydsl.MemberPostRepositoryQuerydsl;
import org.olaz.instasprite_be.domain.member.repository.querydsl.MemberProfileRepositoryQuerydsl;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Extended MemberRepository with cross-module QueryDSL support.
 * Lives in the feed module because it joins Post and Follow data.
 * Used by MemberPostService and MemberService (profile queries that need post/follow counts).
 */
public interface MemberProfileRepository
	extends JpaRepository<Member, Long>, MemberPostRepositoryQuerydsl, MemberProfileRepositoryQuerydsl {
}
