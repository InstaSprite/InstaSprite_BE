package org.olaz.instasprite_be.domain.search.dto;

import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Getter;

import org.olaz.instasprite_be.domain.feed.dto.PostDto;
import org.olaz.instasprite_be.domain.member.dto.MemberDto;

import org.springframework.data.domain.Page;

@Getter
@AllArgsConstructor
public class SearchResponse {

	private SearchType type;
	private List<MemberDto> members;
	private List<PostDto> posts;
	private long totalCount;
	private boolean hasNext;
	private int page;
	private int size;

	public static SearchResponse members(Page<MemberDto> memberPage) {
		return new SearchResponse(
			SearchType.MEMBER, 
			memberPage.getContent(), 
			List.of(),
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
			postPage.getTotalElements(),
			postPage.hasNext(),
			postPage.getNumber(),
			postPage.getSize()
		);
	}
}

