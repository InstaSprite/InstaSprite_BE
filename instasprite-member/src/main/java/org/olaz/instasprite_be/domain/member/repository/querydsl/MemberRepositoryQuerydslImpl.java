package org.olaz.instasprite_be.domain.member.repository.querydsl;

import static org.olaz.instasprite_be.domain.member.entity.QMember.*;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import com.querydsl.core.types.dsl.BooleanExpression;
import com.querydsl.jpa.impl.JPAQueryFactory;

import lombok.RequiredArgsConstructor;

import org.olaz.instasprite_be.domain.member.dto.MemberDto;
import org.olaz.instasprite_be.domain.member.dto.QMemberDto;

@RequiredArgsConstructor
public class MemberRepositoryQuerydslImpl implements MemberRepositoryQuerydsl {

	private final JPAQueryFactory queryFactory;

	@Override
	public Page<MemberDto> searchMemberDtoByUsernameContains(String username, Pageable pageable) {
		final BooleanExpression predicate = member.username.containsIgnoreCase(username);

		final List<MemberDto> members = queryFactory
			.select(new QMemberDto(member))
			.from(member)
			.where(predicate)
			.offset(pageable.getOffset())
			.limit(pageable.getPageSize())
			.orderBy(member.id.desc())
			.fetch();

		final long total = queryFactory
			.selectFrom(member)
			.where(predicate)
			.fetchCount();

		return new PageImpl<>(members, pageable, total);
	}

}
