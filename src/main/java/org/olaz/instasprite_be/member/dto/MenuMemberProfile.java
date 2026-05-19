package org.olaz.instasprite_be.member.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;

import org.olaz.instasprite_be.member.entity.Member;

import lombok.NoArgsConstructor;

@Schema(description = "Top menu user profile model")
@Getter
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class MenuMemberProfile {

	@Schema(description = "User ID (Primary Key)", example = "1")
	private Long memberId;

	@Schema(description = "Username", example = "dlwlrma")
	private String memberUsername;

	@Schema(description = "Profile image URL", example = "https://drive.google.com/file/d/1Gu0DcGCJNs4Vo0bz2U9U6v01d_VwKijs/view?usp=sharing")
	private String memberImageUrl;

	@Schema(description = "Name", example = "John Doe")
	private String memberName;

	@Schema(description = "Is email verified", example = "true")
	private boolean verifiedEmail;

	@Schema(description = "Whether the user has a local password set", example = "true")
	private boolean hasPassword;

	public MenuMemberProfile(Member member) {
		this.memberId = member.getId();
		this.memberUsername = member.getUsername();
		this.memberImageUrl = member.getImage() != null ? member.getImage().getImageUrl() : null;
		this.memberName = member.getName();
		this.verifiedEmail = member.isEmailVerified();
		this.hasPassword = member.hasLocalCredentials();
	}

}

