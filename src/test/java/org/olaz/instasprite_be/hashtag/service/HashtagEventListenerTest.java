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

@ExtendWith(MockitoExtension.class)
class HashtagEventListenerTest {

	@Mock private HashtagService hashtagService;
	@InjectMocks private HashtagEventListener hashtagEventListener;

	@Test
	@DisplayName("onPostCreated should call registerHashtags with postId and content")
	void onPostCreated_callsRegister() {
		// given
		PostCreatedEvent event = new PostCreatedEvent(42L, 1L, "Check out #pixelart #gamedev");

		// when
		hashtagEventListener.onPostCreated(event);

		// then
		verify(hashtagService).registerHashtags(42L, "Check out #pixelart #gamedev");
	}

	@Test
	@DisplayName("onPostDeleted should call unregisterHashtags with postId and content")
	void onPostDeleted_callsUnregister() {
		// given
		PostDeletedEvent event = new PostDeletedEvent(42L, 1L, "Goodbye #pixelart");

		// when
		hashtagEventListener.onPostDeleted(event);

		// then
		verify(hashtagService).unregisterHashtags(42L, "Goodbye #pixelart");
	}
}
