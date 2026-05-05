package org.olaz.instasprite_be.hashtag.service;

import static org.olaz.instasprite_be.global.error.ErrorCode.HASHTAG_NOT_FOUND;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.olaz.instasprite_be.feed.entity.Post;
import org.olaz.instasprite_be.feed.repository.PostRepository;
import org.olaz.instasprite_be.hashtag.dto.HashtagProfileResponse;
import org.olaz.instasprite_be.hashtag.entity.Hashtag;
import org.olaz.instasprite_be.hashtag.entity.HashtagPost;
import org.olaz.instasprite_be.hashtag.repository.HashtagPostRepository;
import org.olaz.instasprite_be.hashtag.repository.HashtagRepository;
import org.olaz.instasprite_be.global.error.exception.EntityNotFoundException;
import org.olaz.instasprite_be.global.util.StringExtractUtil;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class HashtagService {

	private final HashtagRepository hashtagRepository;
	private final HashtagPostRepository hashtagPostRepository;
	private final PostRepository postRepository;
	private final StringExtractUtil stringExtractUtil;

	private String sanitizeHashtag(String tag) {
		if (tag == null) return null;
		String sanitized = tag.trim();
		if (sanitized.startsWith("#")) {
			sanitized = sanitized.substring(1);
		}
		return sanitized.toLowerCase();
	}

	private Set<String> sanitizeHashtags(List<String> hashtags) {
		if (hashtags == null) return new HashSet<>();
		return hashtags.stream()
			.map(this::sanitizeHashtag)
			.filter(t -> !t.isEmpty())
			.collect(Collectors.toSet());
	}

	@Transactional
	public void registerHashtags(Long postId, List<String> hashtags) {
		final Set<String> names = sanitizeHashtags(hashtags);
		if (names.isEmpty()) {
			return;
		}

		final Post post = postRepository.findById(postId).orElse(null);
		if (post == null) {
			log.warn("Post not found for hashtag registration: postId={}", postId);
			return;
		}

		final Map<String, Hashtag> existingHashtags = hashtagRepository.findAllByNameIn(names).stream()
			.collect(Collectors.toMap(Hashtag::getName, h -> h));
		final List<HashtagPost> newHashtagPosts = new ArrayList<>();

		for (String name : names) {
			final Hashtag hashtag;
			if (existingHashtags.containsKey(name)) {
				hashtag = existingHashtags.get(name);
				hashtag.upCount();
			} else {
				hashtag = hashtagRepository.save(new Hashtag(name));
			}

			if (hashtagPostRepository.findByHashtagAndPost(hashtag, post).isEmpty()) {
				newHashtagPosts.add(new HashtagPost(hashtag, post));
			}
		}

		if (!newHashtagPosts.isEmpty()) {
			hashtagPostRepository.saveAllBatch(newHashtagPosts);
		}

		log.debug("Registered {} hashtags for postId={}", names.size(), postId);
	}

	@Transactional
	public void unregisterHashtags(Long postId, List<String> hashtags) {
		final Set<String> names = sanitizeHashtags(hashtags);
		if (names.isEmpty()) {
			return;
		}

		final Map<String, Hashtag> hashtagMap = hashtagRepository.findAllByNameIn(names).stream()
			.collect(Collectors.toMap(Hashtag::getName, h -> h));
		final List<Hashtag> hashtagsToDelete = new ArrayList<>();

		for (String name : names) {
			final Hashtag hashtag = hashtagMap.get(name);
			if (hashtag == null) {
				continue;
			}
			if (hashtag.getCount() <= 1) {
				hashtagsToDelete.add(hashtag);
			} else {
				hashtag.downCount();
			}
		}

		hashtagPostRepository.deleteAllByPostId(postId);

		if (!hashtagsToDelete.isEmpty()) {
			hashtagRepository.deleteAll(hashtagsToDelete);
		}

		log.debug("Unregistered hashtags for postId={}", postId);
	}

	@Transactional
	public void updateHashtags(Long postId, List<String> oldHashtags, List<String> newHashtags) {
		final Set<String> oldSet = sanitizeHashtags(oldHashtags);
		final Set<String> newSet = sanitizeHashtags(newHashtags);

		final List<String> toRemove = new ArrayList<>();
		final List<String> toAdd = new ArrayList<>();

		for (String tag : oldSet) {
			if (!newSet.contains(tag)) {
				toRemove.add(tag);
			}
		}

		for (String tag : newSet) {
			if (!oldSet.contains(tag)) {
				toAdd.add(tag);
			}
		}

		unregisterHashtags(postId, toRemove);
		registerHashtags(postId, toAdd);
	}

	public HashtagProfileResponse getHashtagProfile(String name) {
		final Hashtag hashtag = hashtagRepository.findByName(sanitizeHashtag(name))
			.orElseThrow(() -> new EntityNotFoundException(HASHTAG_NOT_FOUND));

		final long postCount = hashtagPostRepository.countByHashtagId(hashtag.getId());
		return new HashtagProfileResponse(hashtag.getName(), postCount);
	}

	public List<Long> getPostIdsByHashtag(String name, int page, int size) {
		final Hashtag hashtag = hashtagRepository.findByName(sanitizeHashtag(name))
			.orElseThrow(() -> new EntityNotFoundException(HASHTAG_NOT_FOUND));

		final Pageable pageable = PageRequest.of(page, size, Sort.Direction.DESC, "post.id");
		return hashtagPostRepository.findAllWithPostByHashtagId(pageable, hashtag.getId())
			.stream()
			.map(hp -> hp.getPost().getId())
			.toList();
	}

	public List<String> getHashtagsByPostId(Long postId) {
		return hashtagPostRepository.findAllWithHashtagByPostIdIn(List.of(postId))
			.stream()
			.map(hp -> hp.getHashtag().getName())
			.toList();
	}

	public Map<Long, List<String>> getHashtagsMapByPostIds(List<Long> postIds) {
		if (postIds == null || postIds.isEmpty()) return Map.of();
		return hashtagPostRepository.findAllWithHashtagByPostIdIn(postIds)
			.stream()
			.collect(Collectors.groupingBy(
				hp -> hp.getPost().getId(),
				Collectors.mapping(hp -> hp.getHashtag().getName(), Collectors.toList())
			));
	}
}
