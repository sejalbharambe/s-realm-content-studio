package com.srealm.contentstudio.api.controller;

import com.srealm.contentstudio.api.dto.TtsVoiceResponse;
import com.srealm.contentstudio.service.TtsVoiceCatalogService;
import com.srealm.contentstudio.service.VoicePreviewService;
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
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/tts")
public class TtsController {

  private final TtsVoiceCatalogService voiceCatalogService;
  private final VoicePreviewService voicePreviewService;

  public TtsController(TtsVoiceCatalogService voiceCatalogService, VoicePreviewService voicePreviewService) {
    this.voiceCatalogService = voiceCatalogService;
    this.voicePreviewService = voicePreviewService;
  }

  @GetMapping("/voices")
  public List<TtsVoiceResponse> voices() {
    return voiceCatalogService.listVoices();
  }

  @GetMapping("/voices/{voiceId}/preview")
  public ResponseEntity<Resource> previewVoice(@PathVariable String voiceId) {
    Path previewFile = voicePreviewService.generatePreview(voiceId);
    if (!Files.exists(previewFile)) {
      throw new IllegalStateException("Voice preview file not found: " + voiceId);
    }

    Resource resource = new FileSystemResource(previewFile);
    return ResponseEntity.ok()
        .header(
            HttpHeaders.CONTENT_DISPOSITION,
            ContentDisposition.inline().filename(previewFile.getFileName().toString()).build().toString())
        .contentType(MediaType.parseMediaType(contentType(previewFile)))
        .body(resource);
  }

  private String contentType(Path audioFile) {
    return audioFile.getFileName().toString().toLowerCase().endsWith(".mp3")
        ? "audio/mpeg"
        : "audio/wav";
  }
}
