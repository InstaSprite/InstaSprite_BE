package org.olaz.instasprite_be.hashtag.service;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.olaz.instasprite_be.feed.entity.Post;
import org.olaz.instasprite_be.feed.repository.PostRepository;
import org.olaz.instasprite_be.hashtag.entity.Hashtag;
import org.olaz.instasprite_be.hashtag.entity.HashtagPost;
import org.olaz.instasprite_be.hashtag.repository.HashtagPostRepository;
import org.olaz.instasprite_be.hashtag.repository.HashtagRepository;
import org.olaz.instasprite_be.global.util.StringExtractUtil;

@ExtendWith(MockitoExtension.class)
class HashtagServiceTest {

	@Mock private HashtagRepository hashtagRepository;
	@Mock private HashtagPostRepository hashtagPostRepository;
	@Mock private PostRepository postRepository;
	@Mock private StringExtractUtil stringExtractUtil;

	@InjectMocks private HashtagService hashtagService;

	@Nested
	@DisplayName("registerHashtags")
	class RegisterHashtags {

		@Test
		@DisplayName("should create new hashtag and link when post has new tag")
		void createsNewHashtagAndLink() {
			// given
			Post post = mock(Post.class);
			lenient().when(post.getId()).thenReturn(1L);
			when(postRepository.findById(1L)).thenReturn(Optional.of(post));
			when(stringExtractUtil.extractHashtags("Check out #pixelart")).thenReturn(List.of("pixelart"));
			when(hashtagRepository.findAllByNameIn(anySet())).thenReturn(List.of());

			Hashtag savedHashtag = mock(Hashtag.class);
			lenient().when(savedHashtag.getId()).thenReturn(10L);
			lenient().when(savedHashtag.getName()).thenReturn("pixelart");
			when(hashtagRepository.save(any(Hashtag.class))).thenReturn(savedHashtag);
			when(hashtagPostRepository.findByHashtagAndPost(any(), any())).thenReturn(List.of());

			// when
			hashtagService.registerHashtags(1L, "Check out #pixelart");

			// then
			verify(hashtagRepository).save(any(Hashtag.class));
			verify(hashtagPostRepository).saveAllBatch(anyList());
		}

		@Test
		@DisplayName("should increment count for existing hashtag")
		void incrementsCountForExistingHashtag() {
			// given
			Post post = mock(Post.class);
			lenient().when(post.getId()).thenReturn(1L);
			when(postRepository.findById(1L)).thenReturn(Optional.of(post));
			when(stringExtractUtil.extractHashtags("Another #pixelart post")).thenReturn(List.of("pixelart"));

			Hashtag existingHashtag = mock(Hashtag.class);
			when(existingHashtag.getName()).thenReturn("pixelart");
			when(hashtagRepository.findAllByNameIn(anySet())).thenReturn(List.of(existingHashtag));
			when(hashtagPostRepository.findByHashtagAndPost(any(), any())).thenReturn(List.of());

			// when
			hashtagService.registerHashtags(1L, "Another #pixelart post");

			// then
			verify(existingHashtag).upCount();
			verify(hashtagRepository, never()).save(any(Hashtag.class));
		}

		@Test
		@DisplayName("should handle multiple tags in one post")
		void handlesMultipleTags() {
			// given
			Post post = mock(Post.class);
			lenient().when(post.getId()).thenReturn(1L);
			when(postRepository.findById(1L)).thenReturn(Optional.of(post));
			when(stringExtractUtil.extractHashtags("My #art #pixel #gamedev")).thenReturn(List.of("art", "pixel", "gamedev"));
			when(hashtagRepository.findAllByNameIn(anySet())).thenReturn(List.of());

			Hashtag newTag = mock(Hashtag.class);
			when(hashtagRepository.save(any(Hashtag.class))).thenReturn(newTag);
			when(hashtagPostRepository.findByHashtagAndPost(any(), any())).thenReturn(List.of());

			// when
			hashtagService.registerHashtags(1L, "My #art #pixel #gamedev");

			// then
			verify(hashtagRepository, times(3)).save(any(Hashtag.class));
			ArgumentCaptor<List<HashtagPost>> captor = ArgumentCaptor.forClass(List.class);
			verify(hashtagPostRepository).saveAllBatch(captor.capture());
			assertThat(captor.getValue()).hasSize(3);
		}

		@Test
		@DisplayName("should skip when content has no hashtags")
		void skipsWhenNoHashtags() {
			// given
			when(stringExtractUtil.extractHashtags("No tags here")).thenReturn(List.of());

			// when
			hashtagService.registerHashtags(1L, "No tags here");

			// then
			verifyNoInteractions(postRepository, hashtagRepository, hashtagPostRepository);
		}
	}

	@Nested
	@DisplayName("unregisterHashtags")
	class UnregisterHashtags {

		@Test
		@DisplayName("should decrement count and clean up when post deleted")
		void decrementsCountAndCleansUp() {
			// given
			when(stringExtractUtil.extractHashtags("Bye #pixelart")).thenReturn(List.of("pixelart"));

			Hashtag hashtag = mock(Hashtag.class);
			when(hashtag.getName()).thenReturn("pixelart");
			when(hashtag.getCount()).thenReturn(5);
			when(hashtagRepository.findAllByNameIn(Set.of("pixelart"))).thenReturn(List.of(hashtag));

			// when
			hashtagService.unregisterHashtags(1L, "Bye #pixelart");

			// then
			verify(hashtag).downCount();
			verify(hashtagPostRepository).deleteAllByPostId(1L);
			verify(hashtagRepository, never()).deleteAllInBatch(anyList());
		}

		@Test
		@DisplayName("should delete hashtag when count reaches zero")
		void deletesHashtagWhenCountReachesZero() {
			// given
			when(stringExtractUtil.extractHashtags("Last #raretag post")).thenReturn(List.of("raretag"));

			Hashtag hashtag = mock(Hashtag.class);
			when(hashtag.getName()).thenReturn("raretag");
			when(hashtag.getCount()).thenReturn(1);
			when(hashtagRepository.findAllByNameIn(Set.of("raretag"))).thenReturn(List.of(hashtag));

			// when
			hashtagService.unregisterHashtags(1L, "Last #raretag post");

			// then
			verify(hashtagPostRepository).deleteAllByPostId(1L);
			verify(hashtagRepository).deleteAllInBatch(List.of(hashtag));
		}
	}
}
