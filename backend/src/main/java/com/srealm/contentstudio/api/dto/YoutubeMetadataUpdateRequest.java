package com.srealm.contentstudio.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

public record YoutubeMetadataUpdateRequest(
    @NotBlank String title,
    @NotBlank String description,
    @NotNull @Size(min = 1, max = 7) List<@NotBlank String> hashtags,
    @NotNull @Size(min = 1, max = 15) List<@NotBlank String> tags,
    @NotBlank String categoryId,
    @NotBlank String language,
    boolean madeForKids) {}
