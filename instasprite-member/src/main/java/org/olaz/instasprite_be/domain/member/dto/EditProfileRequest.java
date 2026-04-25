package org.olaz.instasprite_be.domain.member.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
public class EditProfileRequest {

	@Schema(description = "Username (alphanumeric + underscore)", example = "dlwlrma", required = true)
	@NotBlank(message = "Please enter username")
	@Size(min = 3, max = 20, message = "Username must be 3 to 20 characters")
	@Pattern(regexp = "^[a-zA-Z0-9_]+$", message = "Username can only contain letters, numbers, and underscores")
	private String memberUsername;

	@Schema(description = "Name", example = "John Doe", required = true)
	@NotBlank(message = "Please enter name")
	@Size(min = 2, max = 20, message = "Name must be 2 to 20 characters")
	private String memberName;

	@Schema(description = "Introduction / bio", example = "Hello everyone", maxLength = 150)
	@Size(max = 150, message = "Introduction must be at most 150 characters")
	private String memberIntroduce;

	@Schema(description = "Email", example = "aaa@gmail.com", required = true)
	@NotBlank(message = "Email is required")
	@Email(message = "Invalid email format")
	@Size(max = 255, message = "Email must be at most 255 characters")
	private String memberEmail;

}
