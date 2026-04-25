package org.olaz.instasprite_be.member.repository.querydsl;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.olaz.instasprite_be.member.dto.MemberDto;

public interface MemberRepositoryQuerydsl {
	Page<MemberDto> searchMemberDtoByUsernameContains(String username, Pageable pageable);
}
