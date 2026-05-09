package org.olaz.instasprite_be.feed.dto;

import java.util.ArrayList;
import java.util.List;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Schema(description = "Post commit request after client-side upload")
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class PostCommitRequest {

	@Schema(description = "Post PK from upload-init", example = "1", required = true)
	@NotNull(message = "Post ID is required.")
	private Long postId;

	@Schema(description = "Post content", example = "Hello everyone!")
	@Size(max = 2200, message = "Post content allows maximum 2,200 characters.")
	private String content;

	@Schema(description = "Comment feature enabled", required = true, example = "true")
	@NotNull(message = "Comment feature flag is required.")
	private Boolean commentFlag;

	@Schema(description = "Post image alt texts")
	private List<String> altTexts = new ArrayList<>();

	@Schema(description = "Post hashtags", example = "[\"art\", \"pixel\"]")
	private List<String> hashtags = new ArrayList<>();
}
