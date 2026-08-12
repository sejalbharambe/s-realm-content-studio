package com.srealm.contentstudio.service;

import com.srealm.contentstudio.api.dto.SubtitleFontResponse;
import com.srealm.contentstudio.api.dto.SubtitleStyleSettingsRequest;
import com.srealm.contentstudio.api.dto.SubtitleStyleSettingsResponse;
import com.srealm.contentstudio.domain.SubtitleStyleSettings;
import com.srealm.contentstudio.domain.VideoProject;
import com.srealm.contentstudio.repository.SubtitleStyleSettingsRepository;
import com.srealm.contentstudio.service.exception.SubtitleStyleException;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SubtitleStyleService {
  private final VideoProjectService projectService;
  private final SubtitleStyleSettingsRepository repository;
  private final SubtitleFontCatalogService fonts;

  public SubtitleStyleService(VideoProjectService projectService, SubtitleStyleSettingsRepository repository,
      SubtitleFontCatalogService fonts) {
    this.projectService = projectService;
    this.repository = repository;
    this.fonts = fonts;
  }

  @Transactional(readOnly = true)
  public SubtitleStyleSettingsResponse get(Long projectId) {
    projectService.findProject(projectId);
    return repository.findByProjectId(projectId).map(SubtitleStyleSettingsResponse::from)
        .orElseGet(() -> SubtitleStyleSettingsResponse.defaults(projectId));
  }

  @Transactional
  public SubtitleStyleSettingsResponse update(Long projectId, SubtitleStyleSettingsRequest request) {
    if (!fonts.isAllowed(request.fontFamily())) {
      throw new SubtitleStyleException("Unsupported subtitle font: " + request.fontFamily());
    }
    VideoProject project = projectService.findProject(projectId);
    SubtitleStyleSettings settings = repository.findByProjectId(projectId).orElseGet(() -> {
      SubtitleStyleSettings created = new SubtitleStyleSettings();
      created.setProject(project);
      project.setSubtitleStyleSettings(created);
      return created;
    });
    settings.setFontFamily(request.fontFamily());
    settings.setFontSize(request.fontSize());
    settings.setTextColor(request.textColor().toUpperCase());
    settings.setOutlineColor(request.outlineColor().toUpperCase());
    settings.setOutlineWidth(request.outlineWidth());
    settings.setPosition(request.position());
    settings.setBold(request.bold());
    settings.setBackgroundEnabled(request.backgroundEnabled());
    settings.setBackgroundColor(request.backgroundColor().toUpperCase());
    settings.setBackgroundOpacity(request.backgroundOpacity());
    if (request.displayMode() != null) {
      settings.setDisplayMode(request.displayMode());
    }
    return SubtitleStyleSettingsResponse.from(repository.save(settings));
  }

  public List<SubtitleFontResponse> fonts() { return fonts.catalog(); }
}
