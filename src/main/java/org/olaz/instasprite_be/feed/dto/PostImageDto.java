package org.olaz.instasprite_be.feed.dto;

import java.util.ArrayList;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.querydsl.core.annotations.QueryProjection;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@NoArgsConstructor
//@AllArgsConstructor
public class PostImageDto {

	@JsonIgnore
	private Long postId;
	private Long id;
	private String postImageUrl;
	private String altText;
	private Integer imageWidth;
	private Integer imageHeight;
	private String dominantColor;
//	@Setter
//    private List<PostTagDto> postTags = new ArrayList<>();

	@QueryProjection
	public PostImageDto(Long postId, Long id, String postImageUrl, String altText, Integer imageWidth,
		Integer imageHeight, String dominantColor) {
		this.postId = postId;
		this.id = id;
		this.postImageUrl = postImageUrl;
		this.altText = altText;
		this.imageWidth = imageWidth;
		this.imageHeight = imageHeight;
		this.dominantColor = dominantColor;
	}

}
