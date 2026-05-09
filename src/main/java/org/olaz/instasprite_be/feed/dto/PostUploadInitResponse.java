package org.olaz.instasprite_be.feed.dto;

import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Getter;

@Schema(description = "Post upload initialization response with pre-signed URLs")
@Getter
@AllArgsConstructor
public class PostUploadInitResponse {

	@Schema(description = "Post PK", example = "1")
	private Long postId;

	@Schema(description = "Upload targets with pre-signed URLs")
	private List<UploadTarget> uploads;

	@Schema(description = "Individual upload target")
	@Getter
	@AllArgsConstructor
	public static class UploadTarget {

		@Schema(description = "S3 object key", example = "posts/1/0.jpeg")
		private String key;

		@Schema(description = "Pre-signed PUT URL", example = "https://s3.amazonaws.com/...")
		private String url;
	}
}
