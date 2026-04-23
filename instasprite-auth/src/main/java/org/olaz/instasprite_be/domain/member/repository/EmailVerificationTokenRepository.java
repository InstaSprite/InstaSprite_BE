package org.olaz.instasprite_be.domain.member.repository;

import org.olaz.instasprite_be.domain.member.entity.EmailVerificationToken;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface EmailVerificationTokenRepository extends JpaRepository<EmailVerificationToken, Long> {
    Optional<EmailVerificationToken> findByTokenHash(String tokenHash);

    @Modifying
    @Query("""
            delete from EmailVerificationToken t
            where t.member.id = :memberId
              and t.usedAt is null
            """)
    int deleteAllUnusedByMemberId(@Param("memberId") Long memberId);
}


