package org.olaz.instasprite_be.hashtag.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;

@Getter
@AllArgsConstructor
public class HashtagProfileResponse {

	private String name;
	private long postCount;

	@Setter
	private String thumbnailImageUrl;

	public HashtagProfileResponse(String name, long postCount) {
		this.name = name;
		this.postCount = postCount;
	}
}
