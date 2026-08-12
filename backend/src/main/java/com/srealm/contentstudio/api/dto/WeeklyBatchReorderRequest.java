package com.srealm.contentstudio.api.dto;

import jakarta.validation.constraints.NotEmpty;
import java.util.List;

public record WeeklyBatchReorderRequest(@NotEmpty List<Long> itemIds) {}
