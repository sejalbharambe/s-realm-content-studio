package com.srealm.contentstudio.api.controller;

import com.srealm.contentstudio.api.dto.YoutubeMetadataResponse;
import com.srealm.contentstudio.api.dto.YoutubeMetadataUpdateRequest;
import com.srealm.contentstudio.service.YoutubeMetadataGenerationService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/weekly-batches/{batchId}/publishing/metadata")
public class YoutubeMetadataController {

  private final YoutubeMetadataGenerationService service;

  public YoutubeMetadataController(YoutubeMetadataGenerationService service) {
    this.service = service;
  }

  @GetMapping
  public List<YoutubeMetadataResponse> list(@PathVariable Long batchId) {
    return service.list(batchId);
  }

  @PostMapping("/generate")
  public List<YoutubeMetadataResponse> generate(@PathVariable Long batchId) {
    return service.generateBatch(batchId);
  }

  @PostMapping("/{metadataId}/regenerate")
  public YoutubeMetadataResponse regenerate(@PathVariable Long batchId, @PathVariable Long metadataId) {
    return service.regenerate(batchId, metadataId);
  }

  @PutMapping("/{metadataId}")
  public YoutubeMetadataResponse update(
      @PathVariable Long batchId,
      @PathVariable Long metadataId,
      @Valid @RequestBody YoutubeMetadataUpdateRequest request) {
    return service.update(batchId, metadataId, request);
  }

  @PostMapping("/{metadataId}/approve")
  public YoutubeMetadataResponse approve(@PathVariable Long batchId, @PathVariable Long metadataId) {
    return service.approve(batchId, metadataId);
  }

  @PostMapping("/approve-all")
  public List<YoutubeMetadataResponse> approveAll(@PathVariable Long batchId) {
    return service.approveAllReady(batchId);
  }
}
