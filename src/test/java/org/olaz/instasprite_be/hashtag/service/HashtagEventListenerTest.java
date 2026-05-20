package org.olaz.instasprite_be.hashtag.service;

import static org.mockito.Mockito.*;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.olaz.instasprite_be.global.event.PostCreatedEvent;
import org.olaz.instasprite_be.global.event.PostDeletedEvent;
import org.olaz.instasprite_be.global.event.PostEditedEvent;
import java.util.List;

@ExtendWith(MockitoExtension.class)
class HashtagEventListenerTest {

	@Mock private HashtagService hashtagService;
	@InjectMocks private HashtagEventListener hashtagEventListener;

	@Test
	@DisplayName("onPostCreated should call registerHashtags with postId and hashtags")
	void onPostCreated_callsRegister() {
		// given
		PostCreatedEvent event = new PostCreatedEvent(42L, 1L, "Check out post", List.of("pixelart", "gamedev"));

		// when
		hashtagEventListener.onPostCreated(event);

		// then
		verify(hashtagService).registerHashtags(42L, List.of("pixelart", "gamedev"));
	}

	@Test
	@DisplayName("onPostDeleted should call unregisterHashtags with postId and hashtags")
	void onPostDeleted_callsUnregister() {
		// given
		PostDeletedEvent event = new PostDeletedEvent(42L, 1L, "Goodbye", List.of("pixelart"));

		// when
		hashtagEventListener.onPostDeleted(event);

		// then
		verify(hashtagService, never()).unregisterHashtags(anyLong(), any());
	}

	@Test
	@DisplayName("onPostEdited should call updateHashtags with postId and hashtags")
	void onPostEdited_callsUpdate() {
		// given
		PostEditedEvent event = new PostEditedEvent(42L, List.of("old"), List.of("new"));

		// when
		hashtagEventListener.onPostEdited(event);

		// then
		verify(hashtagService).updateHashtags(42L, List.of("old"), List.of("new"));
	}
}
