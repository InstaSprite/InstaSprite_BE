//package org.olaz.instasprite_be.search.repository;
//
//import java.util.Optional;
//
//import org.springframework.data.jpa.repository.JpaRepository;
//
//import org.olaz.instasprite_be.search.entity.RecentSearch;
//import org.olaz.instasprite_be.search.repository.querydsl.RecentSearchRepositoryQuerydsl;
//
//public interface RecentSearchRepository extends JpaRepository<RecentSearch, Long>, RecentSearchRepositoryQuerydsl {
//
//	Optional<RecentSearch> findByMemberIdAndSearchId(Long memberId, Long searchId);
//
//	void deleteAllByMemberId(Long memberId);
//
//}
