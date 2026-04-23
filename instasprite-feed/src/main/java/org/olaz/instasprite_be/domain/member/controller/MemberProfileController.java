package org.olaz.instasprite_be.domain.member.controller;

import static org.olaz.instasprite_be.global.result.ResultCode.*;
import static org.olaz.instasprite_be.global.util.UrlConstant.*;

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
import lombok.extern.slf4j.Slf4j;

import org.olaz.instasprite_be.domain.member.dto.MiniProfileResponse;
import org.olaz.instasprite_be.domain.member.dto.UserProfileResponse;
import org.olaz.instasprite_be.domain.member.service.MemberPostService;
import org.olaz.instasprite_be.global.result.ResultResponse;

@Slf4j
@Validated
@Tag(name = "Member Profile API (Feed Module)")
@RestController
@RequiredArgsConstructor
@RequestMapping(API_BASE_V1)
public class MemberProfileController {

	private final MemberPostService memberPostService;

	@Operation(summary = "Get user profile")
	@ApiResponses({
		@ApiResponse(responseCode = "200", description = "M004 - Retrieved user profile."),
		@ApiResponse(responseCode = "400", description = "G003 - Invalid input.\n"
			+ "G004 - Invalid input type.\n"
			+ "M001 - User does not exist."),
		@ApiResponse(responseCode = "401", description = "M003 - Login required.")
	})
	@GetMapping(value = ACCOUNTS_USERNAME)
	public ResponseEntity<ResultResponse> getUserProfile(
			@Parameter(description = "Username", required = true, example = "dlwlrma")
			@PathVariable("username") String username) {
		final UserProfileResponse userProfileResponse = memberPostService.getUserProfile(username);

		return ResponseEntity.ok(ResultResponse.of(GET_USER_PROFILE_SUCCESS, userProfileResponse));
	}

	@Operation(summary = "Get user profile without login")
	@ApiResponses({
		@ApiResponse(responseCode = "200", description = "M004 - Retrieved user profile."),
		@ApiResponse(responseCode = "400", description = "G003 - Invalid input.\n"
			+ "G004 - Invalid input type.\n"
			+ "M001 - User does not exist.")
	})
	@GetMapping(value = ACCOUNTS_USERNAME_WITHOUT)
	public ResponseEntity<ResultResponse> getUserProfileWithoutLogin(
			@Parameter(description = "Username", required = true, example = "dlwlrma")
			@PathVariable("username") String username) {
		final UserProfileResponse userProfileResponse = memberPostService.getUserProfileWithoutLogin(username);

		return ResponseEntity.ok(ResultResponse.of(GET_USER_PROFILE_SUCCESS, userProfileResponse));
	}

	@Operation(summary = "Get mini profile")
	@ApiResponses({
		@ApiResponse(responseCode = "200", description = "M005 - Retrieved mini profile."),
		@ApiResponse(responseCode = "400", description = "G003 - Invalid input.\n"
			+ "G004 - Invalid input type.\n"
			+ "M001 - User does not exist."),
		@ApiResponse(responseCode = "401", description = "M003 - Login required.")
	})
	@GetMapping(value = ACCOUNTS_USERNAME_MINI)
	public ResponseEntity<ResultResponse> getMiniProfile(
			@Parameter(description = "Username", required = true, example = "dlwlrma")
			@PathVariable("username") String username) {
		final MiniProfileResponse miniProfileResponse = memberPostService.getMiniProfile(username);

		return ResponseEntity.ok(ResultResponse.of(GET_MINIPROFILE_SUCCESS, miniProfileResponse));
	}

}
