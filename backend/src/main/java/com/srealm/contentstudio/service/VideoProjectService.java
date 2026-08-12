package com.srealm.contentstudio.service;

import com.srealm.contentstudio.api.dto.CreateVideoProjectRequest;
import com.srealm.contentstudio.api.dto.ProjectTransitionSettingsRequest;
import com.srealm.contentstudio.api.dto.VideoProjectResponse;
import com.srealm.contentstudio.domain.NarrationAudio;
import com.srealm.contentstudio.domain.ProjectStatus;
import com.srealm.contentstudio.domain.VideoProject;
import com.srealm.contentstudio.repository.SubtitleSegmentRepository;
import com.srealm.contentstudio.repository.NarrationAudioRepository;
import com.srealm.contentstudio.repository.VideoProjectBackgroundRepository;
import com.srealm.contentstudio.repository.VideoProjectRepository;
import com.srealm.contentstudio.service.exception.TransitionSettingsException;
import com.srealm.contentstudio.service.exception.VideoProjectNotFoundException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class VideoProjectService {

  private final VideoProjectRepository projectRepository;
  private final NarrationAudioRepository narrationAudioRepository;
  private final VideoProjectBackgroundRepository backgroundRepository;
  private final SubtitleSegmentRepository subtitleSegmentRepository;

  public VideoProjectService(
      VideoProjectRepository projectRepository,
      NarrationAudioRepository narrationAudioRepository,
      VideoProjectBackgroundRepository backgroundRepository,
      SubtitleSegmentRepository subtitleSegmentRepository) {
    this.projectRepository = projectRepository;
    this.narrationAudioRepository = narrationAudioRepository;
    this.backgroundRepository = backgroundRepository;
    this.subtitleSegmentRepository = subtitleSegmentRepository;
  }

  @Transactional
  public VideoProjectResponse createProject(CreateVideoProjectRequest request) {
    VideoProject project = new VideoProject();
    project.setProjectName(request.projectName().trim());
    project.setStoryText(request.storyText().trim());
    project.setStatus(ProjectStatus.VOICE_PENDING);
    return VideoProjectResponse.from(projectRepository.save(project));
  }

  @Transactional(readOnly = true)
  public List<VideoProjectResponse> listProjects() {
    return projectRepository.findAllByOrderByCreatedAtDesc().stream()
        .map(VideoProjectResponse::from)
        .toList();
  }

  @Transactional(readOnly = true)
  public VideoProjectResponse getProject(Long id) {
    return VideoProjectResponse.from(findProject(id));
  }

  @Transactional
  public VideoProjectResponse updateTransitions(Long id, ProjectTransitionSettingsRequest request) {
    VideoProject project = findProject(id);
    if (request.transitionType() == null) {
      throw new TransitionSettingsException("Transition type is required");
    }
    double transitionDuration =
        request.transitionDurationSeconds() == null ? 0d : request.transitionDurationSeconds();
    if (request.transitionType() == com.srealm.contentstudio.domain.TransitionType.NONE) {
      project.setTransitionType(request.transitionType());
      project.setTransitionDurationSeconds(null);
    } else {
      if (transitionDuration < 0.2d) {
        throw new TransitionSettingsException("Transition duration must be at least 0.2 seconds");
      }
      if (transitionDuration > 1.5d) {
        throw new TransitionSettingsException("Transition duration must not exceed 1.5 seconds");
      }
      double shortestClip = backgroundRepository.findAllByProjectIdOrderBySequenceOrderAsc(id).stream()
          .mapToDouble(background -> background.getDurationSeconds() == null ? 0d : background.getDurationSeconds())
          .filter(duration -> duration > 0d)
          .min()
          .orElse(Double.MAX_VALUE);
      if (transitionDuration >= shortestClip) {
        throw new TransitionSettingsException("Transition duration must be shorter than every selected clip");
      }
      project.setTransitionType(request.transitionType());
      project.setTransitionDurationSeconds(transitionDuration);
    }
    return VideoProjectResponse.from(projectRepository.save(project));
  }

  @Transactional
  public void deleteProject(Long id) {
    VideoProject project = findProject(id);
    NarrationAudio narrationAudio = project.getNarrationAudio();
    if (narrationAudio != null) {
      deleteFileQuietly(narrationAudio.getFilePath());
      narrationAudioRepository.delete(narrationAudio);
      project.setNarrationAudio(null);
    }
    backgroundRepository.deleteAllByProjectId(id);
    subtitleSegmentRepository.deleteAllByProjectId(id);
    projectRepository.delete(project);
  }

  @Transactional(readOnly = true)
  public VideoProject findProject(Long id) {
    return projectRepository
        .findById(id)
        .orElseThrow(() -> new VideoProjectNotFoundException("Video project not found: " + id));
  }

  private void deleteFileQuietly(String filePath) {
    try {
      if (filePath != null && !filePath.isBlank()) {
        Files.deleteIfExists(Path.of(filePath));
      }
    } catch (IOException ignored) {
      // Best effort cleanup.
    }
  }
}
