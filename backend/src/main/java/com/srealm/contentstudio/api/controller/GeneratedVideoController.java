package com.srealm.contentstudio.api.controller;

import com.srealm.contentstudio.api.dto.GeneratedVideoResponse;
import com.srealm.contentstudio.api.dto.ProjectAudioSettingsRequest;
import com.srealm.contentstudio.service.GeneratedVideoAudioService;
import com.srealm.contentstudio.service.GeneratedVideoService;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/generated-videos")
public class GeneratedVideoController {

  private final GeneratedVideoService generatedVideoService;
  private final GeneratedVideoAudioService generatedVideoAudioService;

  public GeneratedVideoController(
      GeneratedVideoService generatedVideoService,
      GeneratedVideoAudioService generatedVideoAudioService) {
    this.generatedVideoService = generatedVideoService;
    this.generatedVideoAudioService = generatedVideoAudioService;
  }

  @GetMapping
  public List<GeneratedVideoResponse> listGeneratedVideos() {
    return generatedVideoService.listGeneratedVideos();
  }

  @GetMapping("/{id}")
  public GeneratedVideoResponse getGeneratedVideo(@PathVariable Long id) {
    return generatedVideoService.getGeneratedVideo(id);
  }

  @PutMapping("/{id}/audio")
  public GeneratedVideoResponse applyAudio(
      @PathVariable Long id, @Valid @RequestBody ProjectAudioSettingsRequest request) {
    return generatedVideoAudioService.apply(id, request);
  }

  @GetMapping("/{id}/stream")
  public ResponseEntity<Resource> streamGeneratedVideo(
      @PathVariable Long id, @RequestParam(name = "download", defaultValue = "false") boolean download) {
    return buildVideoResponse(id, download);
  }

  @GetMapping("/{id}/download")
  public ResponseEntity<Resource> downloadGeneratedVideo(@PathVariable Long id) {
    return buildVideoResponse(id, true);
  }

  private ResponseEntity<Resource> buildVideoResponse(Long id, boolean download) {
    GeneratedVideoResponse generatedVideo = generatedVideoService.getGeneratedVideo(id);
    Path filePath = generatedVideoService.resolveVideoPath(id);
    if (!Files.exists(filePath)) {
      throw new com.srealm.contentstudio.service.exception.GeneratedVideoNotFoundException(
          "Generated video file not found: " + id);
    }

    Resource resource = new FileSystemResource(filePath);
    ContentDisposition disposition =
        download
            ? ContentDisposition.attachment().filename(generatedVideo.fileName()).build()
            : ContentDisposition.inline().filename(generatedVideo.fileName()).build();

    return ResponseEntity.ok()
        .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
        .contentType(MediaType.parseMediaType("video/mp4"))
        .body(resource);
  }
}
