package org.olaz.instasprite_be.search.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.never;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import org.olaz.instasprite_be.feed.dto.PostDto;
import org.olaz.instasprite_be.feed.service.PostFeedService;
import org.olaz.instasprite_be.hashtag.repository.HashtagRepository;
import org.olaz.instasprite_be.member.dto.MemberDto;
import org.olaz.instasprite_be.member.repository.MemberRepository;
import org.olaz.instasprite_be.search.dto.SearchResponse;

@ExtendWith(MockitoExtension.class)
@DisplayName("SearchService Unit Tests")
class SearchServiceTest {

    @InjectMocks
    private SearchService searchService;

    @Mock private MemberRepository memberRepository;
    @Mock private PostFeedService postFeedService;
    @Mock private HashtagRepository hashtagRepository;

    @Test
    @DisplayName("should search members when query starts with @")
    void search_byUsername_returnsMembers() {
        Page<MemberDto> memberPage = new PageImpl<>(List.of());
        given(memberRepository.searchMemberDtoByUsernameContains(anyString(), any(Pageable.class)))
                .willReturn(memberPage);

        SearchResponse response = searchService.search("@john", 0, 10);

        assertThat(response).isNotNull();
        verify(memberRepository).searchMemberDtoByUsernameContains(anyString(), any(Pageable.class));
        verify(postFeedService, never()).searchPostsByContent(anyString(), anyInt(), anyInt());
    }

    @Test
    @DisplayName("should search posts when query does not start with @")
    void search_byContent_returnsPosts() {
        Page<PostDto> postPage = new PageImpl<>(List.of());
        given(postFeedService.searchPostsByContent("sunset", 0, 10)).willReturn(postPage);

        SearchResponse response = searchService.search("sunset", 0, 10);

        assertThat(response).isNotNull();
        verify(postFeedService).searchPostsByContent("sunset", 0, 10);
        verify(memberRepository, never()).searchMemberDtoByUsernameContains(anyString(), any(Pageable.class));
    }

    @Test
    @DisplayName("should trim query whitespace")
    void search_trims_whitespace() {
        Page<PostDto> postPage = new PageImpl<>(List.of());
        given(postFeedService.searchPostsByContent("hello", 0, 10)).willReturn(postPage);

        searchService.search("  hello  ", 0, 10);

        verify(postFeedService).searchPostsByContent("hello", 0, 10);
    }

    @Test
    @DisplayName("should throw when member search query is too short")
    void search_memberTooShort_throws() {
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> searchService.search("@a", 0, 10))
            .isInstanceOf(org.olaz.instasprite_be.global.error.exception.InvalidInputException.class);
    }

    @Test
    @DisplayName("should throw when post search query is too short")
    void search_postTooShort_throws() {
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> searchService.search("a", 0, 10))
            .isInstanceOf(org.olaz.instasprite_be.global.error.exception.InvalidInputException.class);
    }

    @Test
    @DisplayName("should return trending posts from PostFeedService")
    void getTrendingPosts_returnsPosts() {
        PostDto mockPost = org.mockito.Mockito.mock(PostDto.class);
        given(postFeedService.getTrendingPosts(15)).willReturn(List.of(mockPost));

        var result = searchService.getTrendingPosts();

        assertThat(result).hasSize(1);
        verify(postFeedService).getTrendingPosts(15);
    }

    @Test
    @DisplayName("should return empty list when no posts exist for trending")
    void getTrendingPosts_empty() {
        given(postFeedService.getTrendingPosts(15)).willReturn(List.of());

        var result = searchService.getTrendingPosts();

        assertThat(result).isEmpty();
    }
}
