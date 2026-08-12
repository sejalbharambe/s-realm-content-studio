package com.srealm.contentstudio.api.dto;

import com.srealm.contentstudio.domain.YoutubePublishingSettings;
import java.time.LocalTime;

public record YoutubePublishingSettingsResponse(
    String timezone,
    LocalTime morningStart,
    LocalTime morningEnd,
    LocalTime afternoonStart,
    LocalTime afternoonEnd,
    LocalTime eveningStart,
    LocalTime eveningEnd,
    String defaultCategoryId,
    String defaultLanguage,
    boolean defaultMadeForKids,
    String brandName,
    String descriptionFooter) {
  public static YoutubePublishingSettingsResponse from(YoutubePublishingSettings s) {
    return new YoutubePublishingSettingsResponse(
        s.getTimezone(),
        s.getMorningStart(),
        s.getMorningEnd(),
        s.getAfternoonStart(),
        s.getAfternoonEnd(),
        s.getEveningStart(),
        s.getEveningEnd(),
        s.getDefaultCategoryId(),
        s.getDefaultLanguage(),
        s.isDefaultMadeForKids(),
        s.getBrandName(),
        s.getDescriptionFooter());
  }
}
