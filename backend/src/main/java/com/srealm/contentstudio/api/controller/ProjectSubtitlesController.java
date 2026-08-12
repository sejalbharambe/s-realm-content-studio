package com.srealm.contentstudio.api.controller;

import com.srealm.contentstudio.api.dto.ProjectSubtitlesResponse;
import com.srealm.contentstudio.api.dto.UpdateSubtitleSegmentsRequest;
import com.srealm.contentstudio.service.SubtitleService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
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
@RequestMapping("/api/projects/{projectId}/subtitles")
public class ProjectSubtitlesController {

  private final SubtitleService subtitleService;

  public ProjectSubtitlesController(SubtitleService subtitleService) {
    this.subtitleService = subtitleService;
  }

  @PostMapping("/generate")
  public ResponseEntity<ProjectSubtitlesResponse> generate(@PathVariable Long projectId) {
    return ResponseEntity.status(HttpStatus.CREATED).body(subtitleService.generateSubtitles(projectId));
  }

  @GetMapping
  public ProjectSubtitlesResponse list(@PathVariable Long projectId) {
    return subtitleService.listSubtitles(projectId);
  }

  @PutMapping
  public ProjectSubtitlesResponse update(
      @PathVariable Long projectId, @Valid @RequestBody UpdateSubtitleSegmentsRequest request) {
    return subtitleService.updateSubtitles(projectId, request);
  }

  @DeleteMapping
  public ResponseEntity<Void> delete(@PathVariable Long projectId) {
    subtitleService.deleteSubtitles(projectId);
    return ResponseEntity.noContent().build();
  }
}
