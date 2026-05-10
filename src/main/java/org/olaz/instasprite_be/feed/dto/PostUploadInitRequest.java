package org.olaz.instasprite_be.feed.dto;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Schema(description = "Post upload initialization request")
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class PostUploadInitRequest {

	@Schema(description = "List of files to upload", required = true)
	@Valid
	@Size(min = 1, max = 10, message = "File count must be between 1 and 10.")
	private List<FileInfo> files;

	@Schema(description = "File metadata")
	@Getter
	@Setter
	@AllArgsConstructor
	@NoArgsConstructor
	public static class FileInfo {

		@Schema(description = "MIME content type", example = "image/jpeg", required = true)
		@NotBlank(message = "Content type is required.")
		private String contentType;

		@Schema(description = "Image width in pixels", example = "1080")
		private Integer width = 1080;

		@Schema(description = "Image height in pixels", example = "1080")
		private Integer height = 1080;

		@Schema(description = "Dominant color hex string", example = "#FF5733")
		private String dominantColor;
	}
}
