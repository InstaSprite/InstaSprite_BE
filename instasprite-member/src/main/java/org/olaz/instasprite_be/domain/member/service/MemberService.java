package org.olaz.instasprite_be.domain.member.service;

import static org.olaz.instasprite_be.global.error.ErrorCode.*;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.olaz.instasprite_be.domain.member.dto.EditProfileRequest;
import org.olaz.instasprite_be.domain.member.dto.EditProfileResponse;
import org.olaz.instasprite_be.domain.member.dto.MenuMemberProfile;
import org.olaz.instasprite_be.domain.member.entity.Member;
import org.olaz.instasprite_be.domain.member.exception.UsernameAlreadyExistException;
import org.olaz.instasprite_be.domain.member.repository.MemberRepository;
import org.olaz.instasprite_be.global.error.exception.EntityNotFoundException;
import org.olaz.instasprite_be.global.util.AuthUtil;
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
	private final AuthUtil authUtil;
	private final MemberRepository memberRepository;
	private final ImageUploader imageUploader;

	public MenuMemberProfile getMenuMemberProfile() {
		final Member member = authUtil.getLoginMember();
		return new MenuMemberProfile(member);
	}

	@Transactional
	public void uploadMemberImage(MultipartFile uploadedImage) {
		final Member member = authUtil.getLoginMember();

		// Delete existing image
		final Image originalImage = member.getImage();
		imageUploader.deleteImage(originalImage, MEMBER_S3_DIRNAME);

		final Image image = imageUploader.uploadImage(uploadedImage, MEMBER_S3_DIRNAME);
		member.uploadImage(image);
		memberRepository.save(member);
	}

	@Transactional
	public void deleteMemberImage() {
		final Member member = authUtil.getLoginMember();
		imageUploader.deleteImage(member.getImage(), MEMBER_S3_DIRNAME);
		member.deleteImage();
		memberRepository.save(member);
	}

	public EditProfileResponse getEditProfile() {
		final Member member = authUtil.getLoginMember();
		return new EditProfileResponse(member);
	}

	@Transactional
	public void editProfile(EditProfileRequest editProfileRequest) {
		final Member member = authUtil.getLoginMember();

		if (memberRepository.existsByUsername(editProfileRequest.getMemberUsername())
			&& !member.getUsername().equals(editProfileRequest.getMemberUsername())) {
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

	private void updateMemberProfile(Member member, EditProfileRequest editProfileRequest) {
		member.updateUsername(editProfileRequest.getMemberUsername());
		member.updateName(editProfileRequest.getMemberName());
		member.updateEmail(editProfileRequest.getMemberEmail());
		member.updateIntroduce(editProfileRequest.getMemberIntroduce());
	}

}
