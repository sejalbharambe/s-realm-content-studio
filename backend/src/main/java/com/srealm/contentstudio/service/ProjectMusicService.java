package com.srealm.contentstudio.service;

import com.srealm.contentstudio.api.dto.ProjectMusicSettingsRequest;
import com.srealm.contentstudio.api.dto.ProjectMusicSettingsResponse;
import com.srealm.contentstudio.domain.ProjectMusicSettings;
import com.srealm.contentstudio.domain.VideoProject;
import com.srealm.contentstudio.repository.ProjectMusicSettingsRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProjectMusicService {

  private final VideoProjectService projectService;
  private final MusicAssetService musicAssetService;
  private final ProjectMusicSettingsRepository repository;

  public ProjectMusicService(
      VideoProjectService projectService,
      MusicAssetService musicAssetService,
      ProjectMusicSettingsRepository repository) {
    this.projectService = projectService;
    this.musicAssetService = musicAssetService;
    this.repository = repository;
  }

  @Transactional(readOnly = true)
  public ProjectMusicSettingsResponse getSettings(Long projectId) {
    projectService.findProject(projectId);
    return repository.findByProjectId(projectId)
        .map(ProjectMusicSettingsResponse::from)
        .orElseGet(() -> ProjectMusicSettingsResponse.none(projectId));
  }

  @Transactional
  public ProjectMusicSettingsResponse updateSettings(
      Long projectId, ProjectMusicSettingsRequest request) {
    VideoProject project = projectService.findProject(projectId);
    ProjectMusicSettings settings = repository.findByProjectId(projectId).orElseGet(() -> {
      ProjectMusicSettings created = new ProjectMusicSettings();
      created.setProject(project);
      project.setMusicSettings(created);
      return created;
    });
    settings.setMusicAsset(
        request.musicAssetId() == null ? null : musicAssetService.findAsset(request.musicAssetId()));
    settings.setVolumePercent(request.volumePercent());
    return ProjectMusicSettingsResponse.from(repository.save(settings));
  }
}
