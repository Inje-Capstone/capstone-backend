package com.injecapstone.capstonebackend.point.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;

public record VideoInningRewardRequest(
        @NotNull @Pattern(regexp = "[A-Za-z0-9_-]{1,64}") String gameId,
        @NotEmpty @Size(max = 500) List<@NotNull @Valid Range> ranges
) {
    public record Range(
            @NotNull @Min(0) @Max(86_400) Integer start,
            @NotNull @Min(1) @Max(86_400) Integer end
    ) {
    }
}