package com.srealm.contentstudio.api.controller;

import com.srealm.contentstudio.api.dto.GeneratedVideoResponse;
import com.srealm.contentstudio.api.dto.RenderProjectRequest;
import com.srealm.contentstudio.service.VideoRenderService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/projects/{projectId}/render")
public class ProjectRenderController {

  private final VideoRenderService videoRenderService;

  public ProjectRenderController(VideoRenderService videoRenderService) {
    this.videoRenderService = videoRenderService;
  }

  @PostMapping
  public ResponseEntity<GeneratedVideoResponse> renderProject(
      @PathVariable Long projectId, @RequestBody(required = false) RenderProjectRequest request) {
    boolean subtitlesEnabled = request != null && request.subtitlesEnabled();
    return ResponseEntity.status(HttpStatus.CREATED)
        .body(videoRenderService.renderProject(projectId, subtitlesEnabled));
  }
}
