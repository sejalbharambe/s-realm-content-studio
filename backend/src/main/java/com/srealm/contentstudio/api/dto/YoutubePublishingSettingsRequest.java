package com.srealm.contentstudio.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.LocalTime;

public record YoutubePublishingSettingsRequest(
    @NotBlank String timezone,
    @NotNull LocalTime morningStart,
    @NotNull LocalTime morningEnd,
    @NotNull LocalTime afternoonStart,
    @NotNull LocalTime afternoonEnd,
    @NotNull LocalTime eveningStart,
    @NotNull LocalTime eveningEnd,
    @NotBlank String defaultCategoryId,
    @NotBlank String defaultLanguage,
    boolean defaultMadeForKids,
    String brandName,
    String descriptionFooter) {}
