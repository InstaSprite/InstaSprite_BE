//package org.olaz.instasprite_be.search.repository;
//
//import java.util.List;
//import java.util.Optional;
//
//import org.springframework.data.jpa.repository.JpaRepository;
//
//import org.olaz.instasprite_be.hashtag.entity.Hashtag;
//import org.olaz.instasprite_be.search.entity.SearchHashtag;
//
//public interface SearchHashtagRepository extends JpaRepository<SearchHashtag, Long> {
//
//	Optional<SearchHashtag> findByHashtagName(String name);
//
//	List<SearchHashtag> findAllByHashtagIn(List<Hashtag> hashtags);
//
//}
