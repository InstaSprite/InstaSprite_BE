package org.olaz.instasprite_be.feed.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import org.olaz.instasprite_be.feed.entity.Bookmark;
import org.olaz.instasprite_be.feed.entity.Post;
import org.olaz.instasprite_be.member.entity.Member;

public interface BookmarkRepository extends JpaRepository<Bookmark, Long> {

	Optional<Bookmark> findByMemberAndPost(Member member, Post post);

	void deleteAllByPost(Post post);

}
