package org.olaz.instasprite_be.search.dto;

import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Getter;

import org.olaz.instasprite_be.feed.dto.PostDto;
import org.olaz.instasprite_be.member.dto.MemberDto;

import org.springframework.data.domain.Page;

@Getter
@AllArgsConstructor
public class SearchResponse {

	private SearchType type;
	private List<MemberDto> members;
	private List<PostDto> posts;
	private String hashtag;
	private long totalCount;
	private boolean hasNext;
	private int page;
	private int size;

	public static SearchResponse members(Page<MemberDto> memberPage) {
		return new SearchResponse(
			SearchType.MEMBER, 
			memberPage.getContent(), 
			List.of(),
			null,
			memberPage.getTotalElements(),
			memberPage.hasNext(),
			memberPage.getNumber(),
			memberPage.getSize()
		);
	}

	public static SearchResponse posts(Page<PostDto> postPage) {
		return new SearchResponse(
			SearchType.POST, 
			List.of(), 
			postPage.getContent(),
			null,
			postPage.getTotalElements(),
			postPage.hasNext(),
			postPage.getNumber(),
			postPage.getSize()
		);
	}

	public static SearchResponse hashtags(Page<PostDto> postPage, String hashtag) {
		return new SearchResponse(
			SearchType.HASHTAG,
			List.of(),
			postPage.getContent(),
			hashtag,
			postPage.getTotalElements(),
			postPage.hasNext(),
			postPage.getNumber(),
			postPage.getSize()
		);
	}
}

