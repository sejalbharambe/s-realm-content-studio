package com.srealm.contentstudio.service;

import com.srealm.contentstudio.api.dto.ProjectSubtitlesResponse;
import com.srealm.contentstudio.api.dto.SubtitleSegmentResponse;
import com.srealm.contentstudio.api.dto.SubtitleSegmentUpdateRequest;
import com.srealm.contentstudio.api.dto.UpdateSubtitleSegmentsRequest;
import com.srealm.contentstudio.domain.NarrationAudio;
import com.srealm.contentstudio.domain.SubtitleSegment;
import com.srealm.contentstudio.domain.VideoProject;
import com.srealm.contentstudio.repository.NarrationAudioRepository;
import com.srealm.contentstudio.repository.SubtitleSegmentRepository;
import com.srealm.contentstudio.repository.VideoProjectRepository;
import com.srealm.contentstudio.service.exception.NarrationAudioNotFoundException;
import com.srealm.contentstudio.service.exception.SubtitleSegmentNotFoundException;
import com.srealm.contentstudio.service.exception.VideoProjectNotFoundException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SubtitleService {

  private final VideoProjectRepository projectRepository;
  private final NarrationAudioRepository narrationAudioRepository;
  private final SubtitleSegmentRepository subtitleSegmentRepository;
  private final SubtitleSegmenter subtitleSegmenter;

  public SubtitleService(
      VideoProjectRepository projectRepository,
      NarrationAudioRepository narrationAudioRepository,
      SubtitleSegmentRepository subtitleSegmentRepository,
      SubtitleSegmenter subtitleSegmenter) {
    this.projectRepository = projectRepository;
    this.narrationAudioRepository = narrationAudioRepository;
    this.subtitleSegmentRepository = subtitleSegmentRepository;
    this.subtitleSegmenter = subtitleSegmenter;
  }

  @Transactional
  public ProjectSubtitlesResponse generateSubtitles(Long projectId) {
    VideoProject project = findProject(projectId);
    NarrationAudio narrationAudio = findNarration(projectId);
    List<SubtitleSegmenter.TimedSubtitleSegment> timedSegments =
        subtitleSegmenter.buildTimedSegments(project.getStoryText(), narrationAudio.getDurationSeconds());
    subtitleSegmentRepository.deleteAllByProjectId(projectId);
    if (timedSegments.isEmpty()) {
      return buildResponse(projectId, narrationAudio.getDurationSeconds(), List.of());
    }
    saveSegments(project, timedSegments);
    return buildResponse(projectId, narrationAudio.getDurationSeconds(), subtitleSegmentRepository.findAllByProjectIdOrderBySequenceOrderAsc(projectId));
  }

  @Transactional(readOnly = true)
  public ProjectSubtitlesResponse listSubtitles(Long projectId) {
    VideoProject project = findProject(projectId);
    NarrationAudio narrationAudio = findNarration(projectId);
    return buildResponse(
        projectId,
        narrationAudio.getDurationSeconds(),
        subtitleSegmentRepository.findAllByProjectIdOrderBySequenceOrderAsc(projectId));
  }

  @Transactional
  public ProjectSubtitlesResponse updateSubtitles(Long projectId, UpdateSubtitleSegmentsRequest request) {
    VideoProject project = findProject(projectId);
    NarrationAudio narrationAudio = findNarration(projectId);
    List<SubtitleSegment> existing = subtitleSegmentRepository.findAllByProjectIdOrderBySequenceOrderAsc(projectId);
    Map<Long, SubtitleSegment> existingById = new LinkedHashMap<>();
    for (SubtitleSegment segment : existing) {
      existingById.put(segment.getId(), segment);
    }

    List<SubtitleSegment> updated = new ArrayList<>(request.subtitles().size());
    for (int index = 0; index < request.subtitles().size(); index++) {
      SubtitleSegmentUpdateRequest item = request.subtitles().get(index);
      SubtitleSegment segment = existingById.get(item.id());
      if (segment == null) {
        throw new SubtitleSegmentNotFoundException("Subtitle segment not found: " + item.id());
      }
      segment.setSequenceOrder(index + 1);
      segment.setText(item.text().trim());
      updated.add(segment);
    }

    subtitleSegmentRepository.saveAll(updated);
    return buildResponse(
        projectId,
        narrationAudio.getDurationSeconds(),
        subtitleSegmentRepository.findAllByProjectIdOrderBySequenceOrderAsc(projectId));
  }

  @Transactional
  public void deleteSubtitles(Long projectId) {
    findProject(projectId);
    subtitleSegmentRepository.deleteAllByProjectId(projectId);
  }

  private void saveSegments(VideoProject project, List<SubtitleSegmenter.TimedSubtitleSegment> timedSegments) {
    List<SubtitleSegment> entities = new ArrayList<>(timedSegments.size());
    for (SubtitleSegmenter.TimedSubtitleSegment timedSegment : timedSegments) {
      SubtitleSegment segment = new SubtitleSegment();
      segment.setProject(project);
      segment.setSequenceOrder(timedSegment.sequenceOrder());
      segment.setText(timedSegment.text());
      segment.setStartTimeSeconds(timedSegment.startTimeSeconds());
      segment.setEndTimeSeconds(timedSegment.endTimeSeconds());
      entities.add(segment);
    }
    subtitleSegmentRepository.saveAll(entities);
  }

  private ProjectSubtitlesResponse buildResponse(
      Long projectId, double narrationDurationSeconds, List<SubtitleSegment> subtitleSegments) {
    List<SubtitleSegmentResponse> subtitles =
        subtitleSegments.stream().map(SubtitleSegmentResponse::from).toList();
    double totalDurationSeconds =
        subtitles.isEmpty()
            ? 0d
            : subtitles.get(subtitles.size() - 1).endTimeSeconds();
    return new ProjectSubtitlesResponse(projectId, narrationDurationSeconds, totalDurationSeconds, subtitles);
  }

  private VideoProject findProject(Long projectId) {
    return projectRepository
        .findById(projectId)
        .orElseThrow(() -> new VideoProjectNotFoundException("Video project not found: " + projectId));
  }

  private NarrationAudio findNarration(Long projectId) {
    return narrationAudioRepository
        .findByProjectId(projectId)
        .orElseThrow(() -> new NarrationAudioNotFoundException("Narration audio not found: " + projectId));
  }
}
