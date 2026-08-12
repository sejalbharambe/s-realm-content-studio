package com.srealm.contentstudio.api.controller;

import com.srealm.contentstudio.api.dto.ProjectBackgroundsResponse;
import com.srealm.contentstudio.api.dto.UpdateProjectBackgroundsRequest;
import com.srealm.contentstudio.service.VideoProjectBackgroundService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/projects/{projectId}/backgrounds")
public class ProjectBackgroundController {

  private final VideoProjectBackgroundService backgroundService;

  public ProjectBackgroundController(VideoProjectBackgroundService backgroundService) {
    this.backgroundService = backgroundService;
  }

  @GetMapping
  public ProjectBackgroundsResponse getBackgrounds(@PathVariable Long projectId) {
    return backgroundService.getBackgrounds(projectId);
  }

  @PostMapping("/auto")
  public ProjectBackgroundsResponse autoSelect(@PathVariable Long projectId) {
    return backgroundService.autoSelectBackgrounds(projectId);
  }

  @PutMapping
  public ProjectBackgroundsResponse updateBackgrounds(
      @PathVariable Long projectId, @Valid @RequestBody UpdateProjectBackgroundsRequest request) {
    return backgroundService.updateBackgrounds(projectId, request);
  }

  @DeleteMapping("/{backgroundId}")
  public ResponseEntity<Void> deleteBackground(
      @PathVariable Long projectId, @PathVariable Long backgroundId) {
    backgroundService.deleteBackground(projectId, backgroundId);
    return ResponseEntity.noContent().build();
  }
}
