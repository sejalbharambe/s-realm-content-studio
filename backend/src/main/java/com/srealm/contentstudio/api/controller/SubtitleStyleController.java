package com.srealm.contentstudio.api.controller;

import com.srealm.contentstudio.api.dto.SubtitleFontResponse;
import com.srealm.contentstudio.api.dto.SubtitleStyleSettingsRequest;
import com.srealm.contentstudio.api.dto.SubtitleStyleSettingsResponse;
import com.srealm.contentstudio.service.SubtitleStyleService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class SubtitleStyleController {
  private final SubtitleStyleService service;
  public SubtitleStyleController(SubtitleStyleService service) { this.service = service; }
  @GetMapping("/subtitle-styles/fonts")
  public List<SubtitleFontResponse> fonts() { return service.fonts(); }
  @GetMapping("/projects/{projectId}/subtitle-style")
  public SubtitleStyleSettingsResponse get(@PathVariable Long projectId) { return service.get(projectId); }
  @PutMapping("/projects/{projectId}/subtitle-style")
  public SubtitleStyleSettingsResponse update(@PathVariable Long projectId,
      @Valid @RequestBody SubtitleStyleSettingsRequest request) { return service.update(projectId, request); }
}
