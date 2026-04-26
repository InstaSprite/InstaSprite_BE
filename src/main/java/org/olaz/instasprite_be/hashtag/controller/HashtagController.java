package org.olaz.instasprite_be.hashtag.controller;

import static org.olaz.instasprite_be.global.result.ResultCode.*;
import static org.olaz.instasprite_be.global.util.UrlConstant.*;

import jakarta.validation.constraints.NotBlank;

import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

import org.olaz.instasprite_be.hashtag.dto.HashtagProfileResponse;
import org.olaz.instasprite_be.hashtag.service.HashtagService;
import org.olaz.instasprite_be.global.result.ResultResponse;

@Tag(name = "Hashtag API")
@Validated
@RestController
@RequestMapping(API_BASE_V1 + HASHTAGS)
@RequiredArgsConstructor
public class HashtagController {

	private final HashtagService hashtagService;

	@Operation(summary = "Get hashtag profile")
	@ApiResponses({
		@ApiResponse(responseCode = "200", description = "H004 - Hashtag profile retrieved successfully."),
		@ApiResponse(responseCode = "400", description = "H001 - Hashtag does not exist."),
		@ApiResponse(responseCode = "401", description = "M003 - Login required.")
	})
	@GetMapping(HASHTAGS_NAME_PATH)
	public ResponseEntity<ResultResponse> getHashtagProfile(
		@Parameter(description = "Hashtag name", required = true, example = "pixelart")
		@NotBlank(message = "Hashtag is required.") @PathVariable String hashtag) {
		final HashtagProfileResponse response = hashtagService.getHashtagProfile(hashtag);

		return ResponseEntity.ok(ResultResponse.of(GET_HASHTAG_PROFILE_SUCCESS, response));
	}

	@Operation(summary = "Get hashtag profile without login")
	@ApiResponses({
		@ApiResponse(responseCode = "200", description = "H004 - Hashtag profile retrieved successfully."),
		@ApiResponse(responseCode = "400", description = "H001 - Hashtag does not exist.")
	})
	@GetMapping(HASHTAGS_NAME_WITHOUT_PATH)
	public ResponseEntity<ResultResponse> getHashtagProfileWithoutLogin(
		@Parameter(description = "Hashtag name", required = true, example = "pixelart")
		@NotBlank(message = "Hashtag is required.") @PathVariable String hashtag) {
		final HashtagProfileResponse response = hashtagService.getHashtagProfile(hashtag);

		return ResponseEntity.ok(ResultResponse.of(GET_HASHTAG_PROFILE_SUCCESS, response));
	}
}
