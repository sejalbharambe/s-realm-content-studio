package com.srealm.contentstudio.api.dto;

import com.srealm.contentstudio.domain.SubtitlePosition;
import com.srealm.contentstudio.domain.SubtitleDisplayMode;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;

public record SubtitleStyleSettingsRequest(
    @NotBlank String fontFamily,
    @Min(24) @Max(96) int fontSize,
    @NotBlank @Pattern(regexp = "^#[0-9A-Fa-f]{6}$") String textColor,
    @NotBlank @Pattern(regexp = "^#[0-9A-Fa-f]{6}$") String outlineColor,
    @DecimalMin("0.0") @DecimalMax("8.0") double outlineWidth,
    @NotNull SubtitlePosition position,
    boolean bold,
    boolean backgroundEnabled,
    @NotBlank @Pattern(regexp = "^#[0-9A-Fa-f]{6}$") String backgroundColor,
    @Min(0) @Max(100) int backgroundOpacity,
    SubtitleDisplayMode displayMode) {}
