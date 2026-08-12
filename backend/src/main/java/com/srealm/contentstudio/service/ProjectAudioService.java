package com.srealm.contentstudio.service;

import com.srealm.contentstudio.api.dto.ProjectAudioSettingsRequest;
import com.srealm.contentstudio.api.dto.ProjectAudioSettingsResponse;
import com.srealm.contentstudio.domain.ProjectAudioSettings;
import com.srealm.contentstudio.domain.VideoProject;
import com.srealm.contentstudio.repository.ProjectAudioSettingsRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProjectAudioService {
  private final VideoProjectService projectService;
  private final ProjectAudioSettingsRepository repository;

  public ProjectAudioService(
      VideoProjectService projectService, ProjectAudioSettingsRepository repository) {
    this.projectService = projectService;
    this.repository = repository;
  }

  @Transactional(readOnly = true)
  public ProjectAudioSettingsResponse getSettings(Long projectId) {
    projectService.findProject(projectId);
    return repository.findByProjectId(projectId)
        .map(ProjectAudioSettingsResponse::from)
        .orElseGet(() -> ProjectAudioSettingsResponse.defaults(projectId));
  }

  @Transactional
  public ProjectAudioSettingsResponse updateSettings(
      Long projectId, ProjectAudioSettingsRequest request) {
    VideoProject project = projectService.findProject(projectId);
    ProjectAudioSettings settings = repository.findByProjectId(projectId).orElseGet(() -> {
      ProjectAudioSettings created = new ProjectAudioSettings();
      created.setProject(project);
      project.setAudioSettings(created);
      return created;
    });
    settings.setNarrationVolumePercent(request.narrationVolumePercent());
    settings.setOriginalVideoAudioVolumePercent(request.originalVideoAudioVolumePercent());
    settings.setMuteOriginalVideoAudio(request.muteOriginalVideoAudio());
    return ProjectAudioSettingsResponse.from(repository.save(settings));
  }
}
