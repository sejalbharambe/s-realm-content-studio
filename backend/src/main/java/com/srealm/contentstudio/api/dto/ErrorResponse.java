package com.srealm.contentstudio.api.dto;

import java.time.Instant;

public record ErrorResponse(String code, String message, Instant timestamp, String path) {}
