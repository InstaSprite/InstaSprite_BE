package org.olaz.instasprite_be.search.service;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;

import org.olaz.instasprite_be.feed.dto.PostDto;
import org.olaz.instasprite_be.feed.service.PostFeedService;
import org.olaz.instasprite_be.hashtag.dto.HashtagDto;
import org.olaz.instasprite_be.hashtag.repository.HashtagRepository;
import org.olaz.instasprite_be.member.dto.MemberDto;
import org.olaz.instasprite_be.member.repository.MemberRepository;
import org.olaz.instasprite_be.search.dto.SearchResponse;

@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class SearchService {

	private final MemberRepository memberRepository;
	private final PostFeedService postFeedService;
	private final HashtagRepository hashtagRepository;

	private static final int TRENDING_LIMIT = 15;

	public List<PostDto> getTrendingPosts() {
		return postFeedService.getTrendingPosts(TRENDING_LIMIT);
	}

	public SearchResponse search(String rawQuery, int page, int size) {
		final String query = rawQuery.trim();
		final Pageable pageable = PageRequest.of(page, size, Sort.Direction.DESC, "id");

		if (query.startsWith("#")) {
			final String tag = query.substring(1);
			if (tag.length() < 2) {
				throw new org.olaz.instasprite_be.global.error.exception.InvalidInputException(
					java.util.List.of(new org.olaz.instasprite_be.global.error.ErrorResponse.FieldError("q", query, "Search query for hashtag must have at least 2 characters after '#'."))
				);
			}
			final Page<PostDto> posts = postFeedService.getPostsByHashtag(tag, page, size);
			return SearchResponse.hashtags(posts, tag);
		}

		if (query.startsWith("@")) {
			final String username = query.substring(1);
			if (username.length() < 2) {
				throw new org.olaz.instasprite_be.global.error.exception.InvalidInputException(
					java.util.List.of(new org.olaz.instasprite_be.global.error.ErrorResponse.FieldError("q", query, "Search query for member must have at least 2 characters after '@'."))
				);
			}
			final Page<MemberDto> members = memberRepository.searchMemberDtoByUsernameContains(username, pageable);
			return SearchResponse.members(members);
		}

		if (query.length() < 2) {
			throw new org.olaz.instasprite_be.global.error.exception.InvalidInputException(
				java.util.List.of(new org.olaz.instasprite_be.global.error.ErrorResponse.FieldError("q", query, "Search query must have at least 2 characters."))
			);
		}

		final Page<PostDto> posts = postFeedService.searchPostsByContent(query, page, size);
		return SearchResponse.posts(posts);
	}
}
