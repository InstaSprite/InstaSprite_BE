package org.olaz.instasprite_be.feed.repository.querydsl;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import org.olaz.instasprite_be.feed.dto.PostDto;

public interface PostRepositoryQuerydsl {

	Page<PostDto> findPostDtoPageOfFollowingMembersOrHashtagsByMemberId(Long memberId, Pageable pageable);

	Optional<PostDto> findPostDtoByPostIdAndMemberId(Long postId, Long memberId);

	Optional<PostDto> findPostDtoWithoutLoginByPostId(Long postId);

	Page<PostDto> findPostDtoPageByMemberIdAndPostIdIn(Pageable pageable, Long memberId, List<Long> postIds);

	Page<PostDto> findAllPostDtoPage(Pageable pageable, Long memberId);

	Page<PostDto> findAllPostDtoPageWithoutLogin(Pageable pageable);

	List<PostDto> findAllPostDtoWithCursor(Long cursor, int size, Long memberId);

	List<PostDto> findFollowedPostDtoWithCursor(Long cursor, int size, Long memberId);

	List<PostDto> findAllPostDtoWithoutLoginWithCursor(Long cursor, int size);

	Optional<PostDto> findMostLikedPostDto();

	Page<PostDto> searchPostDtoByContentContains(String content, Pageable pageable, Long memberId);

	Page<PostDto> findPostDtoPageWithoutLoginByPostIdIn(Pageable pageable, List<Long> postIds);

	List<PostDto> findTopPostDtosByLikeCount(int limit);

}
