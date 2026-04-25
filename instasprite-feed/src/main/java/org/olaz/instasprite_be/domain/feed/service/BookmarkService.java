package org.olaz.instasprite_be.domain.feed.service;

import static org.olaz.instasprite_be.global.error.ErrorCode.*;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;

import org.olaz.instasprite_be.domain.feed.entity.Bookmark;
import org.olaz.instasprite_be.domain.feed.entity.Post;
import org.olaz.instasprite_be.domain.feed.exception.BookmarkMyselfFailException;
import org.olaz.instasprite_be.domain.feed.repository.BookmarkRepository;
import org.olaz.instasprite_be.domain.feed.repository.PostRepository;
import org.olaz.instasprite_be.domain.member.entity.Member;
import org.olaz.instasprite_be.global.error.exception.EntityAlreadyExistException;
import org.olaz.instasprite_be.global.error.exception.EntityNotFoundException;
import org.olaz.instasprite_be.global.util.AuthUtil;

@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class BookmarkService {

	private final BookmarkRepository bookmarkRepository;
	private final PostRepository postRepository;
	private final AuthUtil authUtil;

	@Transactional
	public void bookmark(Long postId) {
		final Post post = getPost(postId);
		final Member loginMember = authUtil.getLoginMember();

		if (post.getMember().getId().equals(loginMember.getId())) {
			throw new BookmarkMyselfFailException();
		}

		if (bookmarkRepository.findByMemberAndPost(loginMember, post).isPresent()) {
			throw new EntityAlreadyExistException(BOOKMARK_ALREADY_EXIST);
		}

		bookmarkRepository.save(new Bookmark(loginMember, post));
	}

	@Transactional
	public void unBookmark(Long postId) {
		final Post post = getPost(postId);
		final Member loginMember = authUtil.getLoginMember();
		
		final Bookmark bookmark = bookmarkRepository.findByMemberAndPost(loginMember, post)
			.orElseThrow(() -> new EntityNotFoundException(BOOKMARK_NOT_FOUND));
			
		bookmarkRepository.delete(bookmark);
	}

	@Transactional
	public void deleteAll(Post post) {
		bookmarkRepository.deleteAllByPost(post);
	}

	private Post getPost(Long postId) {
		return postRepository.findById(postId)
			.orElseThrow(() -> new EntityNotFoundException(POST_NOT_FOUND));
	}
}
