package org.olaz.instasprite_be.domain.follow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
@Schema(description = "Follow counts response")
public class FollowCountsDto {
    @Schema(description = "Number of followers", example = "150")
    private long followers;

    @Schema(description = "Number of people this user is following", example = "200")
    private long following;
}
