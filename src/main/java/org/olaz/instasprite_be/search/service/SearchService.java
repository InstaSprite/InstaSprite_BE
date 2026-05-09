package org.olaz.instasprite_be.search.service;

import lombok.RequiredArgsConstructor;
import org.olaz.instasprite_be.feed.dto.PostDto;
import org.olaz.instasprite_be.feed.service.PostFeedService;
import org.olaz.instasprite_be.global.error.ErrorResponse;
import org.olaz.instasprite_be.global.error.exception.InvalidInputException;
import org.olaz.instasprite_be.hashtag.repository.HashtagRepository;
import org.olaz.instasprite_be.member.dto.MemberDto;
import org.olaz.instasprite_be.member.repository.MemberRepository;
import org.olaz.instasprite_be.search.dto.SearchResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class SearchService {


    private final MemberRepository memberRepository;
    private final PostFeedService postFeedService;
    private final HashtagRepository hashtagRepository;

    private static final int TRENDING_LIMIT = 15;
    private static final int MIN_SEARCH_CHARACTER = 1;

    public List<PostDto> getTrendingPosts() {
        return postFeedService.getTrendingPosts(TRENDING_LIMIT);
    }

    public SearchResponse search(String rawQuery, int page, int size) {
        final String query = rawQuery.trim();
        final Pageable pageable = PageRequest.of(page, size, Sort.Direction.DESC, "id");

        if (query.startsWith("#")) {
            final String tag = query.substring(1);
            if (tag.length() < MIN_SEARCH_CHARACTER) {
                throw new InvalidInputException(
                        List.of(new ErrorResponse.FieldError("q", query, "Search query must have at least " + MIN_SEARCH_CHARACTER + " character."))
                );
            }
            final Page<PostDto> posts = postFeedService.getPostsByHashtag(tag, page, size);
            return SearchResponse.hashtags(posts, tag);
        }

        if (query.startsWith("@")) {
            final String username = query.substring(1);
            if (username.length() < MIN_SEARCH_CHARACTER) {
                throw new InvalidInputException(
                        List.of(new ErrorResponse.FieldError("q", query, "Search query must have at least " + MIN_SEARCH_CHARACTER + " character."))
                );
            }
            final Page<MemberDto> members = memberRepository.searchMemberDtoByUsernameContains(username, pageable);
            return SearchResponse.members(members);
        }

        if (query.length() < MIN_SEARCH_CHARACTER) {
            throw new InvalidInputException(
                    List.of(new ErrorResponse.FieldError("q", query, "Search query must have at least " + MIN_SEARCH_CHARACTER + " character."))
            );
        }

        final Page<PostDto> posts = postFeedService.searchPostsByContent(query, page, size);
        return SearchResponse.posts(posts);
    }
}
