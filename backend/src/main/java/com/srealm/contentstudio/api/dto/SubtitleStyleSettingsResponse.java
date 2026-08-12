package com.srealm.contentstudio.api.dto;

import com.srealm.contentstudio.domain.SubtitlePosition;
import com.srealm.contentstudio.domain.SubtitleDisplayMode;
import com.srealm.contentstudio.domain.SubtitleStyleSettings;

public record SubtitleStyleSettingsResponse(
    Long projectId, String fontFamily, int fontSize, String textColor, String outlineColor,
    double outlineWidth, SubtitlePosition position, boolean bold, boolean backgroundEnabled,
    String backgroundColor, int backgroundOpacity, SubtitleDisplayMode displayMode) {
  public static SubtitleStyleSettingsResponse defaults(Long projectId) {
    return new SubtitleStyleSettingsResponse(projectId, "Arial", 48, "#FFFFFF", "#000000", 2d,
        SubtitlePosition.BOTTOM, false, false, "#000000", 65, SubtitleDisplayMode.SENTENCE);
  }
  public static SubtitleStyleSettingsResponse from(SubtitleStyleSettings value) {
    return new SubtitleStyleSettingsResponse(value.getProject().getId(), value.getFontFamily(), value.getFontSize(),
        value.getTextColor(), value.getOutlineColor(), value.getOutlineWidth(), value.getPosition(), value.isBold(),
        value.isBackgroundEnabled(), value.getBackgroundColor(), value.getBackgroundOpacity(), value.getDisplayMode());
  }
}
