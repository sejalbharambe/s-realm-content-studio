package com.srealm.contentstudio.api.controller;

import com.srealm.contentstudio.api.dto.ProjectMusicSettingsRequest;
import com.srealm.contentstudio.api.dto.ProjectMusicSettingsResponse;
import com.srealm.contentstudio.service.ProjectMusicService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/projects/{projectId}/music")
public class ProjectMusicController {
  private final ProjectMusicService service;
  public ProjectMusicController(ProjectMusicService service) { this.service = service; }

  @GetMapping
  public ProjectMusicSettingsResponse get(@PathVariable Long projectId) {
    return service.getSettings(projectId);
  }

  @PutMapping
  public ProjectMusicSettingsResponse update(
      @PathVariable Long projectId, @Valid @RequestBody ProjectMusicSettingsRequest request) {
    return service.updateSettings(projectId, request);
  }
}
