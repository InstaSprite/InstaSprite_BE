package org.olaz.instasprite_be.feed.repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import org.olaz.instasprite_be.feed.entity.Post;
import org.olaz.instasprite_be.feed.entity.PostStatus;
import org.olaz.instasprite_be.feed.repository.querydsl.PostRepositoryQuerydsl;

public interface PostRepository extends JpaRepository<Post, Long>, PostRepositoryQuerydsl {

	@Query("select p from Post p join fetch p.member where p.id = :postId")
	Optional<Post> findWithMemberById(@Param("postId") Long postId);

	List<Post> findTop3ByMemberIdOrderByIdDesc(Long memberId);

	List<Post> findAllByStatusAndUploadDateBefore(PostStatus status, LocalDateTime before);

}
