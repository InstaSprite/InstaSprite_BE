package org.olaz.instasprite_be.feed.controller;

import static org.olaz.instasprite_be.global.result.ResultCode.*;
import static org.olaz.instasprite_be.global.util.ConstantUtils.*;
import static org.olaz.instasprite_be.global.util.UrlConstant.*;

import java.util.List;

import jakarta.validation.Valid;

import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

import org.olaz.instasprite_be.feed.dto.CursorPageResponse;
import org.olaz.instasprite_be.feed.dto.PostCommitRequest;
import org.olaz.instasprite_be.feed.dto.PostDto;
import org.olaz.instasprite_be.feed.dto.PostEditRequest;
import org.olaz.instasprite_be.feed.dto.PostUploadInitRequest;
import org.olaz.instasprite_be.feed.dto.PostUploadInitResponse;
import org.olaz.instasprite_be.feed.dto.PostUploadResponse;
import org.olaz.instasprite_be.feed.service.BookmarkService;
import org.olaz.instasprite_be.feed.service.PostFeedService;
import org.olaz.instasprite_be.feed.service.PostLikeService;
import org.olaz.instasprite_be.feed.service.PostService;
import org.olaz.instasprite_be.member.dto.LikeMemberDto;
import org.olaz.instasprite_be.global.result.ResultResponse;
import org.olaz.instasprite_be.global.util.AuthUtil;
import org.olaz.instasprite_be.global.util.ratelimit.InMemoryRateLimiter;
import org.olaz.instasprite_be.global.util.ratelimit.RateLimitPolicy;

@Tag(name = "Post API")
@RestController
@RequiredArgsConstructor
@RequestMapping(API_BASE_V1 + POSTS)
public class PostController {

	private static final int BASE_POST_SIZE = 10;

	private final PostService postService;
	private final PostFeedService postFeedService;
	private final PostLikeService postLikeService;
	private final BookmarkService bookmarkService;
	private final AuthUtil authUtil;
	private final InMemoryRateLimiter rateLimiter;

	@Operation(summary = "Initialize post upload session")
	@ApiResponses({
		@ApiResponse(responseCode = "200", description = "P001 - Upload session initialized."),
		@ApiResponse(responseCode = "400", description = "G003 - Invalid input.\n"
			+ "P011 - Unsupported content type for post image."),
		@ApiResponse(responseCode = "401", description = "M003 - Login required.\n"
			+ "M018 - Email is not verified."),
	})
	@PostMapping(POST_UPLOAD_INIT_PATH)
	public ResponseEntity<ResultResponse> uploadInit(@Valid @RequestBody PostUploadInitRequest request) {
		rateLimiter.consumeOrThrow(
			"post:upload:" + authUtil.getLoginMemberId(),
			RateLimitPolicy.POST_UPLOAD_CAPACITY,
			RateLimitPolicy.POST_UPLOAD_REFILL, 1);
		final PostUploadInitResponse response = postService.initUpload(request);

		return ResponseEntity.ok(ResultResponse.of(UPLOAD_INIT_SUCCESS, response));
	}

	@Operation(summary = "Commit post after client-side upload")
	@ApiResponses({
		@ApiResponse(responseCode = "200", description = "P013 - Post committed successfully."),
		@ApiResponse(responseCode = "400", description = "G003 - Invalid input.\n"
			+ "P001 - Post does not exist.\n"
			+ "P009 - Some images were not uploaded to storage.\n"
			+ "P010 - Post is not in uploading status."),
		@ApiResponse(responseCode = "401", description = "M003 - Login required."),
	})
	@PostMapping(POST_COMMIT_PATH)
	public ResponseEntity<ResultResponse> commitPost(@Valid @RequestBody PostCommitRequest request) {
		final PostUploadResponse response = postService.commitPost(request);

		return ResponseEntity.ok(ResultResponse.of(COMMIT_POST_SUCCESS, response));
	}

	@Operation(summary = "Get paginated post list")
	@ApiResponses({
		@ApiResponse(responseCode = "200", description = "P005 - Post list page retrieved successfully."),
		@ApiResponse(responseCode = "400", description = "G003 - Invalid input.\n"
			+ "G004 - Invalid input type."),
		@ApiResponse(responseCode = "401", description = "M003 - Login required."),
	})
	@GetMapping
	public ResponseEntity<ResultResponse> getPostPage(
			@Parameter(description = "Cursor (post ID) for pagination", example = "100") @RequestParam(required = false) Long cursor) {
		final CursorPageResponse<PostDto> response = postFeedService.getFollowedPostDtoWithCursor(cursor, BASE_POST_SIZE);

		return ResponseEntity.ok(ResultResponse.of(GET_POST_PAGE_SUCCESS, response));
	}

	@Operation(summary = "Get 10 most recent posts")
	@ApiResponses({
		@ApiResponse(responseCode = "200", description = "P006 - 10 most recent posts retrieved successfully."),
		@ApiResponse(responseCode = "401", description = "M003 - Login required."),
	})
	@GetMapping(POST_RECENT_PATH)
	public ResponseEntity<ResultResponse> getRecent10Posts() {
		final List<PostDto> postList = postFeedService.getPostDtoPageForAllUsers(BASE_POST_SIZE, BASE_PAGE_NUMBER).getContent();

		return ResponseEntity.ok(ResultResponse.of(GET_RECENT_POSTS_SUCCESS, postList));
	}

	@Operation(summary = "Get paginated recent posts from all users")
	@ApiResponses({
		@ApiResponse(responseCode = "200", description = "P006 - Recent posts page retrieved successfully."),
		@ApiResponse(responseCode = "400", description = "G003 - Invalid input.\n"
			+ "G004 - Invalid input type."),
		@ApiResponse(responseCode = "401", description = "M003 - Login required."),
	})
	@GetMapping(POST_RECENT_PATH + "/page")
	public ResponseEntity<ResultResponse> getRecentPostsPage(
			@Parameter(description = "Cursor (post ID) for pagination", example = "100") @RequestParam(required = false) Long cursor) {
		final CursorPageResponse<PostDto> response = postFeedService.getPostDtoWithCursor(cursor, BASE_POST_SIZE);

		return ResponseEntity.ok(ResultResponse.of(GET_RECENT_POSTS_SUCCESS, response));
	}

	@Operation(summary = "Get paginated recent posts from all users without login")
	@ApiResponses({
		@ApiResponse(responseCode = "200", description = "P006 - Recent posts page retrieved successfully."),
		@ApiResponse(responseCode = "400", description = "G003 - Invalid input.\n"
			+ "G004 - Invalid input type.")
	})
	@GetMapping(POST_RECENT_PATH + "/page/without")
	public ResponseEntity<ResultResponse> getRecentPostsPageWithoutLogin(
			@Parameter(description = "Cursor (post ID) for pagination", example = "100") @RequestParam(required = false) Long cursor) {
		final CursorPageResponse<PostDto> response = postFeedService.getPostDtoWithoutLoginWithCursor(cursor, BASE_POST_SIZE);

		return ResponseEntity.ok(ResultResponse.of(GET_RECENT_POSTS_SUCCESS, response));
	}

	@Operation(summary = "Get paginated post list without login")
	@ApiResponses({
		@ApiResponse(responseCode = "200", description = "P005 - Post list page retrieved successfully."),
		@ApiResponse(responseCode = "400", description = "G003 - Invalid input.\n"
			+ "G004 - Invalid input type.")
	})
	@GetMapping("/without")
	public ResponseEntity<ResultResponse> getPostPageWithoutLogin(
			@Parameter(description = "Cursor (post ID) for pagination", example = "100") @RequestParam(required = false) Long cursor) {
		final CursorPageResponse<PostDto> response = postFeedService.getPostDtoWithoutLoginWithCursor(cursor, BASE_POST_SIZE);

		return ResponseEntity.ok(ResultResponse.of(GET_POST_PAGE_SUCCESS, response));
	}

	@Operation(summary = "Edit post")
	@ApiResponses({
		@ApiResponse(responseCode = "200", description = "P003 - Post edited successfully."),
		@ApiResponse(responseCode = "400", description = "G003 - Invalid input.\n"
			+ "P001 - Post does not exist.\n"
			+ "P008 - Only the author can edit this post."),
		@ApiResponse(responseCode = "401", description = "M003 - Login required."),
	})
	@PutMapping(POST_ID_PATH)
	public ResponseEntity<ResultResponse> editPost(
			@Parameter(description = "Post PK", example = "1", required = true) @PathVariable Long postId,
			@Valid @RequestBody PostEditRequest request) {
		postService.edit(postId, request);

		return ResponseEntity.ok(ResultResponse.of(UPDATE_POST_SUCCESS));
	}

	@Operation(summary = "Delete post")
	@ApiResponses({
		@ApiResponse(responseCode = "200", description = "P002 - Post deleted successfully."),
		@ApiResponse(responseCode = "400", description = "G003 - Invalid input.\n"
			+ "G004 - Invalid input type.\n"
			+ "P001 - Post does not exist.\n"
			+ "P002 - Only the post author can delete the post."),
		@ApiResponse(responseCode = "401", description = "M003 - Login required."),
	})
	@DeleteMapping
	public ResponseEntity<ResultResponse> deletePost(
			@Parameter(description = "Post PK", example = "1", required = true) @RequestParam Long postId) {
		postService.delete(postId);

		return ResponseEntity.ok(ResultResponse.of(DELETE_POST_SUCCESS));
	}

	@Operation(summary = "Get post")
	@ApiResponses({
		@ApiResponse(responseCode = "200", description = "P004 - Post retrieved successfully."),
		@ApiResponse(responseCode = "400", description = "G003 - Invalid input.\n"
			+ "G004 - Invalid input type.\n"
			+ "P001 - Post does not exist."),
		@ApiResponse(responseCode = "401", description = "M003 - Login required."),
	})
	@GetMapping(POST_ID_PATH)
	public ResponseEntity<ResultResponse> getPost(
			@Parameter(description = "Post PK", example = "1", required = true) @PathVariable Long postId) {
		final PostDto response = postFeedService.getPostDto(postId);

		return ResponseEntity.ok(ResultResponse.of(GET_POST_SUCCESS, response));
	}

	@Operation(summary = "Get post without login")
	@ApiResponses({
		@ApiResponse(responseCode = "200", description = "P004 - Post retrieved successfully."),
		@ApiResponse(responseCode = "400", description = "G003 - Invalid input.\n"
			+ "G004 - Invalid input type.\n"
			+ "P001 - Post does not exist."),
	})
	@GetMapping(POST_ID_WITHOUT_PATH)
	public ResponseEntity<ResultResponse> getPostWithoutLogin(
			@Parameter(description = "Post PK", example = "1", required = true) @PathVariable Long postId) {
		final PostDto response = postFeedService.getPostDtoWithoutLogin(postId);

		return ResponseEntity.ok(ResultResponse.of(GET_POST_SUCCESS, response));
	}

	@Operation(summary = "Like post")
	@ApiResponses({
		@ApiResponse(responseCode = "200", description = "P007 - Post liked successfully."),
		@ApiResponse(responseCode = "400", description = "G003 - Invalid input.\n"
			+ "G004 - Invalid input type.\n"
			+ "P001 - Post does not exist.\n"
			+ "P004 - Member has already liked this post."),
		@ApiResponse(responseCode = "401", description = "M003 - Login required."),
	})
	@PostMapping(POST_LIKE_PATH)
	public ResponseEntity<ResultResponse> likePost(
			@Parameter(description = "Post PK", example = "1", required = true) @RequestParam Long postId) {
		rateLimiter.consumeOrThrow(
			"post:like:" + authUtil.getLoginMemberId(),
			RateLimitPolicy.LIKE_CAPACITY,
			RateLimitPolicy.LIKE_REFILL, 1);
		postLikeService.likePost(postId);

		return ResponseEntity.ok(ResultResponse.of(LIKE_POST_SUCCESS));
	}

	@Operation(summary = "Unlike post")
	@ApiResponses({
		@ApiResponse(responseCode = "200", description = "P008 - Post unliked successfully."),
		@ApiResponse(responseCode = "400", description = "G003 - Invalid input.\n"
			+ "G004 - Invalid input type.\n"
			+ "P001 - Post does not exist.\n"
			+ "P003 - Member has not liked this post."),
		@ApiResponse(responseCode = "401", description = "M003 - Login required."),
	})
	@DeleteMapping(POST_LIKE_PATH)
	public ResponseEntity<ResultResponse> unlikePost(
			@Parameter(description = "Post PK", example = "1", required = true) @RequestParam Long postId) {
		rateLimiter.consumeOrThrow(
			"post:like:" + authUtil.getLoginMemberId(),
			RateLimitPolicy.LIKE_CAPACITY,
			RateLimitPolicy.LIKE_REFILL, 1);
		postLikeService.unlikePost(postId);

		return ResponseEntity.ok(ResultResponse.of(UNLIKE_POST_SUCCESS));
	}

	@Operation(summary = "Get paginated list of members who liked post")
	@ApiResponses({
		@ApiResponse(responseCode = "200", description = "P009 - Member list page who liked post retrieved successfully."),
		@ApiResponse(responseCode = "400", description = "G003 - Invalid input.\n"
			+ "G004 - Invalid input type."),
		@ApiResponse(responseCode = "401", description = "M003 - Login required."),
	})
	@GetMapping({POST_ID_LIKES_PATH, POST_ID_LIKES_WITHOUT_PATH})
	public ResponseEntity<ResultResponse> getMembersLikedPost(
		@Parameter(description = "Post PK", example = "1", required = true) @PathVariable Long postId,
		@Parameter(description = "Page number", example = "1", required = true) @RequestParam int page,
		@Parameter(description = "Items per page", example = "10", required = true) @RequestParam int size) {
		page = (page == BASE_PAGE_NUMBER ? BASE_PAGE_NUMBER : page - PAGE_ADJUSTMENT_VALUE);
		final Page<LikeMemberDto> response = postLikeService.getPostLikeMembersDtoPage(postId, page, size);

		return ResponseEntity.ok(ResultResponse.of(GET_POST_LIKES_SUCCESS, response));
	}

	@Operation(summary = "Bookmark post")
	@ApiResponses({
		@ApiResponse(responseCode = "200", description = "BK001 - Post bookmarked successfully."),
		@ApiResponse(responseCode = "400", description = "G003 - Invalid input.\n"
			+ "G004 - Invalid input type.\n"
			+ "P001 - Post does not exist.\n"
			+ "BK001 - This post has already been saved."),
		@ApiResponse(responseCode = "401", description = "M003 - Login required."),
	})
	@PostMapping(POST_SAVE_PATH)
	public ResponseEntity<ResultResponse> bookmarkPost(
			@Parameter(description = "Post PK", example = "1", required = true) @RequestParam Long postId) {
		bookmarkService.bookmark(postId);

		return ResponseEntity.ok(ResultResponse.of(BOOKMARK_POST_SUCCESS));
	}

	@Operation(summary = "Remove bookmark from post")
	@ApiResponses({
		@ApiResponse(responseCode = "200", description = "BK002 - Post bookmark removed successfully."),
		@ApiResponse(responseCode = "400", description = "G003 - Invalid input.\n"
			+ "G004 - Invalid input type.\n"
			+ "P001 - Post does not exist.\n"
			+ "BK002 - This post has not been saved yet."),
		@ApiResponse(responseCode = "401", description = "M003 - Login required."),
	})
	@DeleteMapping(POST_SAVE_PATH)
	public ResponseEntity<ResultResponse> unBookmarkPost(
			@Parameter(description = "Post PK", example = "1", required = true) @RequestParam Long postId) {
		bookmarkService.unBookmark(postId);

		return ResponseEntity.ok(ResultResponse.of(UNBOOKMARK_POST_SUCCESS));
	}

	@Operation(summary = "Get paginated hashtag post list")
	@ApiResponses({
		@ApiResponse(responseCode = "200", description = "H005 - Hashtag post list retrieved successfully"),
		@ApiResponse(responseCode = "400", description = "G003 - Invalid input.\n"
			+ "G004 - Invalid input type.\n"
			+ "H001 - Hashtag does not exist."),
		@ApiResponse(responseCode = "401", description = "M003 - Login required."),
	})
	@GetMapping(POST_HASHTAGS_PATH)
	public ResponseEntity<ResultResponse> getHashtagPosts(
			@Parameter(description = "Page number", example = "1", required = true) @RequestParam int page,
			@Parameter(description = "Items per page", example = "10", required = true) @RequestParam int size,
			@Parameter(description = "Hashtag", example = "#pixelart") @RequestParam(required = false, defaultValue = "") String hashtag) {
		page = (page == BASE_PAGE_NUMBER ? BASE_PAGE_NUMBER : page - PAGE_ADJUSTMENT_VALUE);
		final String tag = hashtag.startsWith("#") ? hashtag.substring(1) : hashtag;
		final Page<PostDto> response = postFeedService.getPostsByHashtag(tag, page, size);

		return ResponseEntity.ok(ResultResponse.of(GET_HASHTAG_POSTS_SUCCESS, response));
	}

	@Operation(summary = "Get paginated hashtag post list without login")
	@ApiResponses({
		@ApiResponse(responseCode = "200", description = "H005 - Hashtag post list retrieved successfully"),
		@ApiResponse(responseCode = "400", description = "G003 - Invalid input.\n"
			+ "G004 - Invalid input type.\n"
			+ "H001 - Hashtag does not exist.")
	})
	@GetMapping(POST_HASHTAGS_WITHOUT_PATH)
	public ResponseEntity<ResultResponse> getHashtagPostsWithoutLogin(
			@Parameter(description = "Page number", example = "1", required = true) @RequestParam int page,
			@Parameter(description = "Items per page", example = "10", required = true) @RequestParam int size,
			@Parameter(description = "Hashtag", example = "#pixelart") @RequestParam(required = false, defaultValue = "") String hashtag) {
		page = (page == BASE_PAGE_NUMBER ? BASE_PAGE_NUMBER : page - PAGE_ADJUSTMENT_VALUE);
		final String tag = hashtag.startsWith("#") ? hashtag.substring(1) : hashtag;
		final Page<PostDto> response = postFeedService.getPostsByHashtagWithoutLogin(tag, page, size);

		return ResponseEntity.ok(ResultResponse.of(GET_HASHTAG_POSTS_SUCCESS, response));
	}

	@Operation(summary = "Get most liked post")
	@ApiResponses({
		@ApiResponse(responseCode = "200", description = "P012 - Most liked post retrieved successfully."),
		@ApiResponse(responseCode = "400", description = "G003 - Invalid input.\n"
			+ "G004 - Invalid input type."),
	})
	@GetMapping("/most-liked")
	public ResponseEntity<ResultResponse> getMostLikedPost() {
		final PostDto response = postFeedService.getMostLikedPostDto();

		return ResponseEntity.ok(ResultResponse.of(MOST_LIKED_POSTS_SUCCESS, response));
	}

}
