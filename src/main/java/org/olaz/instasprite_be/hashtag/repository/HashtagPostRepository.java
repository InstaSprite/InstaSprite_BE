package org.olaz.instasprite_be.hashtag.repository;

import java.util.List;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import org.olaz.instasprite_be.feed.entity.Post;
import org.olaz.instasprite_be.hashtag.entity.Hashtag;
import org.olaz.instasprite_be.hashtag.entity.HashtagPost;
import org.olaz.instasprite_be.hashtag.repository.jdbc.HashtagPostRepositoryJdbc;

public interface HashtagPostRepository extends JpaRepository<HashtagPost, Long>, HashtagPostRepositoryJdbc {

	List<HashtagPost> findAllByPost(Post post);

	List<HashtagPost> findByHashtagAndPost(Hashtag hashtag, Post post);

	void deleteAllByPostId(Long postId);

	@Query("select hp from HashtagPost hp join fetch hp.post where hp.hashtag.id = :hashtagId")
	List<HashtagPost> findAllWithPostByHashtagId(Pageable pageable, @Param("hashtagId") Long hashtagId);

	@Query("select count(hp) from HashtagPost hp where hp.hashtag.id = :hashtagId")
	long countByHashtagId(@Param("hashtagId") Long hashtagId);

	@Query("select hp from HashtagPost hp join fetch hp.hashtag where hp.post.id in :postIds")
	List<HashtagPost> findAllWithHashtagByPostIdIn(@Param("postIds") List<Long> postIds);
}
