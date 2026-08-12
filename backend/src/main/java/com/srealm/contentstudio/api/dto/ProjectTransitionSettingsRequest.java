package com.srealm.contentstudio.api.dto;

import com.srealm.contentstudio.domain.TransitionType;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

public record ProjectTransitionSettingsRequest(
    @NotNull TransitionType transitionType,
    @PositiveOrZero Double transitionDurationSeconds) {}
