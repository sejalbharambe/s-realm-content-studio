package com.srealm.contentstudio.api.controller;

import com.srealm.contentstudio.api.dto.ProjectAudioSettingsRequest;
import com.srealm.contentstudio.api.dto.ProjectAudioSettingsResponse;
import com.srealm.contentstudio.service.ProjectAudioService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/projects/{projectId}/audio")
public class ProjectAudioController {
  private final ProjectAudioService service;
  public ProjectAudioController(ProjectAudioService service) { this.service = service; }

  @GetMapping
  public ProjectAudioSettingsResponse get(@PathVariable Long projectId) {
    return service.getSettings(projectId);
  }

  @PutMapping
  public ProjectAudioSettingsResponse update(
      @PathVariable Long projectId, @Valid @RequestBody ProjectAudioSettingsRequest request) {
    return service.updateSettings(projectId, request);
  }
}
