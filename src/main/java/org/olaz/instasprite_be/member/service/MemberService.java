package org.olaz.instasprite_be.member.service;

import static org.olaz.instasprite_be.global.error.ErrorCode.*;

import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.multipart.MultipartFile;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.olaz.instasprite_be.member.dto.EditProfileRequest;
import org.olaz.instasprite_be.member.dto.SetPasswordRequest;
import org.olaz.instasprite_be.member.dto.EditProfileResponse;
import org.olaz.instasprite_be.member.dto.MenuMemberProfile;
import org.olaz.instasprite_be.member.entity.Member;
import org.olaz.instasprite_be.member.exception.UsernameAlreadyExistException;
import org.olaz.instasprite_be.member.repository.MemberRepository;
import org.olaz.instasprite_be.global.error.exception.InvalidInputException;
import org.olaz.instasprite_be.global.util.AuthUtil;
import org.olaz.instasprite_be.global.util.CacheKey;
import org.olaz.instasprite_be.global.vo.Image;
import org.olaz.instasprite_be.infra.storage.ImageUploader;

/**
 * Core member operations: menu profile, image upload, profile edit.
 * User profile with post/follow counts is handled by MemberPostService in feed module.
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MemberService {

	private static final String MEMBER_S3_DIRNAME = "member";

	/** Maximum file size for profile images (5 MB) */
	private static final long MAX_IMAGE_SIZE_BYTES = 5 * 1024 * 1024;

	private static final java.util.Set<String> ALLOWED_CONTENT_TYPES = java.util.Set.of(
			"image/jpeg", "image/png", "image/webp"
	);

	private final AuthUtil authUtil;
	private final MemberRepository memberRepository;
	private final ImageUploader imageUploader;
	private final PasswordEncoder passwordEncoder;

	@Cacheable(value = CacheKey.PROFILES, key = "T(org.springframework.security.core.context.SecurityContextHolder).getContext().getAuthentication().getName()")
	public MenuMemberProfile getMenuMemberProfile() {
		final Member member = authUtil.getLoginMember();
		return new MenuMemberProfile(member);
	}

	@Transactional
	@CacheEvict(value = CacheKey.PROFILES, key = "T(org.springframework.security.core.context.SecurityContextHolder).getContext().getAuthentication().getName()")
	public void uploadMemberImage(MultipartFile uploadedImage) {
		validateImageFile(uploadedImage);

		final Member member = authUtil.getLoginMember();

		// Delete existing image
		final Image originalImage = member.getImage();
		imageUploader.deleteImage(originalImage, MEMBER_S3_DIRNAME);

		final Image image = imageUploader.uploadImage(uploadedImage, MEMBER_S3_DIRNAME);
		member.uploadImage(image);
		memberRepository.save(member);
	}

	@Transactional
	@CacheEvict(value = CacheKey.PROFILES, key = "T(org.springframework.security.core.context.SecurityContextHolder).getContext().getAuthentication().getName()")
	public void deleteMemberImage() {
		final Member member = authUtil.getLoginMember();
		imageUploader.deleteImage(member.getImage(), MEMBER_S3_DIRNAME);
		member.deleteImage();
		memberRepository.save(member);
	}

	// We don't cache getEditProfile because it returns detailed info that should be fresh for editing,
	// but we could if needed. Since it's infrequently called, leaving it uncached is fine.
	public EditProfileResponse getEditProfile() {
		final Member member = authUtil.getLoginMember();
		return new EditProfileResponse(member);
	}

	@Transactional
	@CacheEvict(value = CacheKey.PROFILES, key = "T(org.springframework.security.core.context.SecurityContextHolder).getContext().getAuthentication().getName()")
	public void editProfile(EditProfileRequest editProfileRequest) {
		final Member member = authUtil.getLoginMember();

		String newUsername = editProfileRequest.getMemberUsername().trim();
		editProfileRequest.setMemberUsername(newUsername);

		String newEmail = editProfileRequest.getMemberEmail().trim();
		editProfileRequest.setMemberEmail(newEmail);

		if (memberRepository.existsByUsername(newUsername)
			&& !member.getUsername().equals(newUsername)) {
			throw new UsernameAlreadyExistException();
		}

		updateMemberProfile(member, editProfileRequest);
	}

	/**
	 * Username availability check
	 */
	public boolean isUsernameAvailable(String username) {
		return !memberRepository.existsByUsername(username);
	}

	/**
	 * Set a local password for a Google-only account, upgrading it to LINKED.
	 */
	@Transactional
	public void setPasswordForGoogleAccount(SetPasswordRequest request) {
		final Member member = authUtil.getLoginMember();
		if (member.hasLocalCredentials()) {
			throw new org.olaz.instasprite_be.global.error.exception.BusinessException(INPUT_VALUE_INVALID);
		}
		member.linkLocal(passwordEncoder.encode(request.getPassword()));
		memberRepository.save(member);
		log.info("Password set for Google-only member: {}", member.getUsername());
	}

	// ── Private helpers ──────────────────────────────────────

	private void updateMemberProfile(Member member, EditProfileRequest request) {
		member.updateUsername(request.getMemberUsername().trim());
		member.updateName(request.getMemberName().trim());
		member.updateEmail(request.getMemberEmail().trim());

		// Sanitize introduction: strip HTML tags, trim
		String introduce = request.getMemberIntroduce();
		if (introduce != null) {
			introduce = introduce.replaceAll("<[^>]*>", "").trim();
			if (introduce.isEmpty()) {
				introduce = null;
			}
		}
		member.updateIntroduce(introduce);
	}

	private void validateImageFile(MultipartFile file) {
		if (file == null || file.isEmpty()) {
			throw new org.olaz.instasprite_be.global.error.exception.BusinessException(INPUT_VALUE_INVALID);
		}

		if (file.getSize() > MAX_IMAGE_SIZE_BYTES) {
			throw new org.olaz.instasprite_be.global.error.exception.BusinessException(INPUT_VALUE_INVALID);
		}

		String contentType = file.getContentType();
		if (contentType == null || !ALLOWED_CONTENT_TYPES.contains(contentType.toLowerCase())) {
			throw new org.olaz.instasprite_be.global.error.exception.NotSupportedImageTypeException();
		}
	}

}
