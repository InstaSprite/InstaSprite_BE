package org.olaz.instasprite_be.feed.scheduler;

import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.TimeUnit;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.olaz.instasprite_be.feed.entity.Post;
import org.olaz.instasprite_be.feed.entity.PostStatus;
import org.olaz.instasprite_be.feed.repository.PostRepository;
import org.olaz.instasprite_be.feed.service.PostImageService;

@Slf4j
@Component
@RequiredArgsConstructor
public class StaleDraftCleanupScheduler {

	private final PostRepository postRepository;
	private final PostImageService postImageService;

	@Scheduled(fixedRate = 30, timeUnit = TimeUnit.MINUTES)
	@Transactional
	public void cleanupStaleDrafts() {
		LocalDateTime cutoff = LocalDateTime.now().minusHours(1);
		List<Post> staleDrafts = postRepository.findAllByStatusAndUploadDateBefore(PostStatus.UPLOADING, cutoff);

		if (staleDrafts.isEmpty()) {
			return;
		}

		log.info("Cleaning up {} stale draft posts", staleDrafts.size());

		for (Post draft : staleDrafts) {
			postImageService.deleteAll(draft);
			postRepository.delete(draft);
		}

		log.info("Stale draft cleanup completed");
	}
}
