package com.srealm.contentstudio.api.controller;

import com.srealm.contentstudio.api.dto.VoiceGenerationRequest;
import com.srealm.contentstudio.api.dto.VoiceGenerationResponse;
import com.srealm.contentstudio.service.VoiceGenerationService;
import jakarta.validation.Valid;
import java.nio.file.Files;
import java.nio.file.Path;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import com.srealm.contentstudio.service.exception.NarrationAudioNotFoundException;

@RestController
@RequestMapping("/api/projects")
public class ProjectVoiceController {

  private final VoiceGenerationService voiceGenerationService;

  public ProjectVoiceController(VoiceGenerationService voiceGenerationService) {
    this.voiceGenerationService = voiceGenerationService;
  }

  @PostMapping("/{id}/voice")
  public VoiceGenerationResponse generateVoice(
      @PathVariable Long id, @Valid @RequestBody VoiceGenerationRequest request) {
    return voiceGenerationService.generateVoice(id, request.selectedVoice());
  }

  @GetMapping("/{id}/narration/audio")
  public ResponseEntity<Resource> narrationAudio(@PathVariable Long id) {
    Path audioFile =
        voiceGenerationService
            .getNarrationFile(id)
            .orElseThrow(() -> new NarrationAudioNotFoundException("Narration audio not found: " + id));
    Resource resource = new FileSystemResource(audioFile);
    String contentType = detectContentType(audioFile);
    String fileName = audioFile.getFileName().toString();

    return ResponseEntity.ok()
        .header(
            HttpHeaders.CONTENT_DISPOSITION,
            ContentDisposition.inline().filename(fileName).build().toString())
        .contentType(MediaType.parseMediaType(contentType))
        .body(resource);
  }

  private String detectContentType(Path audioFile) {
    String fileName = audioFile.getFileName().toString().toLowerCase();
    if (fileName.endsWith(".wav")) {
      return "audio/wav";
    }
    if (fileName.endsWith(".mp3")) {
      return "audio/mpeg";
    }
    if (fileName.endsWith(".m4a")) {
      return "audio/mp4";
    }
    return "application/octet-stream";
  }
}
