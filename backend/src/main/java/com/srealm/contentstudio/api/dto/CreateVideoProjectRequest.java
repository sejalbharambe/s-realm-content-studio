package com.srealm.contentstudio.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateVideoProjectRequest(
    @NotBlank(message = "Project name is required") @Size(max = 120, message = "Project name is too long")
        String projectName,
    @NotBlank(message = "Story is required")
        @Size(min = 100, max = 20000, message = "Story must be at least 100 characters")
        String storyText) {}
