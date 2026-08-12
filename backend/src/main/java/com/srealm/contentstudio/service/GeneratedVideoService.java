package com.srealm.contentstudio.service;

import com.srealm.contentstudio.api.dto.GeneratedVideoResponse;
import com.srealm.contentstudio.domain.GeneratedVideo;
import com.srealm.contentstudio.domain.GeneratedVideoStatus;
import com.srealm.contentstudio.repository.GeneratedVideoRepository;
import com.srealm.contentstudio.service.exception.GeneratedVideoNotFoundException;
import com.srealm.contentstudio.service.VideoMetadata;
import java.nio.file.Path;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class GeneratedVideoService {

  private static final Logger LOGGER = LoggerFactory.getLogger(GeneratedVideoService.class);

  private final GeneratedVideoRepository generatedVideoRepository;

  public GeneratedVideoService(GeneratedVideoRepository generatedVideoRepository) {
    this.generatedVideoRepository = generatedVideoRepository;
  }

  @Transactional(readOnly = true)
  public List<GeneratedVideoResponse> listGeneratedVideos() {
    return generatedVideoRepository.findAllByOrderByCreatedAtDesc().stream()
        .map(GeneratedVideoResponse::from)
        .toList();
  }

  @Transactional(readOnly = true)
  public GeneratedVideoResponse getGeneratedVideo(Long id) {
    return GeneratedVideoResponse.from(findGeneratedVideo(id));
  }

  @Transactional(readOnly = true)
  public GeneratedVideo findGeneratedVideo(Long id) {
    return generatedVideoRepository
        .findById(id)
        .orElseThrow(() -> new GeneratedVideoNotFoundException("Generated video not found: " + id));
  }

  @Transactional
  public GeneratedVideo createRenderingRecord(
      Long projectId,
      String fileName,
      Path filePath,
      Double durationSeconds,
      Integer width,
      Integer height,
      int narrationVolumePercent,
      int originalVideoAudioVolumePercent,
      boolean muteOriginalVideoAudio) {
    GeneratedVideo video = new GeneratedVideo();
    video.setProjectId(projectId);
    video.setFileName(fileName);
    video.setFilePath(filePath.toAbsolutePath().toString());
    video.setDurationSeconds(durationSeconds);
    video.setWidth(width);
    video.setHeight(height);
    video.setNarrationVolumePercent(narrationVolumePercent);
    video.setOriginalVideoAudioVolumePercent(originalVideoAudioVolumePercent);
    video.setMuteOriginalVideoAudio(muteOriginalVideoAudio);
    video.setStatus(GeneratedVideoStatus.RENDERING);
    video.setFileSize(null);
    return generatedVideoRepository.save(video);
  }

  @Transactional
  public GeneratedVideo markCompleted(Long id, long fileSize) {
    GeneratedVideo video = findGeneratedVideo(id);
    video.setStatus(GeneratedVideoStatus.COMPLETED);
    video.setFileSize(fileSize);
    return generatedVideoRepository.save(video);
  }

  @Transactional
  public GeneratedVideo markCompleted(Long id, VideoMetadata metadata, long fileSize) {
    GeneratedVideo video = findGeneratedVideo(id);
    video.setStatus(GeneratedVideoStatus.COMPLETED);
    video.setDurationSeconds(metadata.durationSeconds());
    video.setWidth(metadata.width());
    video.setHeight(metadata.height());
    video.setFileSize(fileSize);
    return generatedVideoRepository.save(video);
  }

  @Transactional
  public GeneratedVideo markFailed(Long id) {
    GeneratedVideo video = findGeneratedVideo(id);
    video.setStatus(GeneratedVideoStatus.FAILED);
    return generatedVideoRepository.save(video);
  }

  @EventListener(ApplicationReadyEvent.class)
  @Transactional
  public void recoverInterruptedRenders() {
    List<GeneratedVideo> interrupted =
        generatedVideoRepository.findAllByStatus(GeneratedVideoStatus.RENDERING);
    if (interrupted.isEmpty()) {
      return;
    }
    interrupted.forEach(video -> video.setStatus(GeneratedVideoStatus.FAILED));
    generatedVideoRepository.saveAll(interrupted);
    LOGGER.warn("Marked {} interrupted video render(s) as failed during startup", interrupted.size());
  }

  @Transactional(readOnly = true)
  public Path resolveVideoPath(Long id) {
    return Path.of(findGeneratedVideo(id).getFilePath());
  }
}
