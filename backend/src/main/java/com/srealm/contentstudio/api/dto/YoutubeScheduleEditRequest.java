package com.srealm.contentstudio.api.dto;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDateTime;
public record YoutubeScheduleEditRequest(@NotNull LocalDateTime scheduledLocalDateTime) {}
