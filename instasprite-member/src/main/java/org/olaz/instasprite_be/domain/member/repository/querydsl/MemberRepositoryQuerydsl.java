package org.olaz.instasprite_be.domain.member.repository.querydsl;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.olaz.instasprite_be.domain.member.dto.MemberDto;

public interface MemberRepositoryQuerydsl {
	Page<MemberDto> searchMemberDtoByUsernameContains(String username, Pageable pageable);
}
