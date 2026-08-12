package com.srealm.contentstudio.api.dto;

public record YoutubeMetadataQualityResponse(
    int titleLength,
    boolean titleLengthWithinTargetRange,
    boolean descriptionPresent,
    boolean hashtagsPresent,
    boolean tagsPresent,
    boolean duplicateTitleWarning,
    boolean duplicateDescriptionWarning) {}
