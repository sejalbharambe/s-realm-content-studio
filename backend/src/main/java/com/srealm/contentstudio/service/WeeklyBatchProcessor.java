package com.srealm.contentstudio.service;

import com.srealm.contentstudio.api.dto.GeneratedVideoResponse;
import com.srealm.contentstudio.domain.ProjectStatus;
import com.srealm.contentstudio.domain.VideoProject;
import com.srealm.contentstudio.domain.WeeklyBatch;
import com.srealm.contentstudio.domain.WeeklyBatchItem;
import com.srealm.contentstudio.domain.WeeklyBatchItemStatus;
import com.srealm.contentstudio.domain.WeeklyBatchStatus;
import com.srealm.contentstudio.repository.VideoProjectRepository;
import com.srealm.contentstudio.repository.WeeklyBatchItemRepository;
import com.srealm.contentstudio.repository.WeeklyBatchRepository;
import java.util.List;
import java.util.concurrent.Executor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Service;

@Service
public class WeeklyBatchProcessor implements ApplicationRunner {
  private static final Logger LOGGER = LoggerFactory.getLogger(WeeklyBatchProcessor.class);
  private final Executor executor;
  private final WeeklyBatchRepository batches;
  private final WeeklyBatchItemRepository items;
  private final VideoProjectRepository projects;
  private final VoiceGenerationService voiceGeneration;
  private final VideoProjectBackgroundService backgrounds;
  private final SubtitleService subtitles;
  private final VideoRenderService renderer;
  private final WeeklyBatchService batchService;

  public WeeklyBatchProcessor(
      @Qualifier("weeklyBatchExecutor") Executor executor,
      WeeklyBatchRepository batches,
      WeeklyBatchItemRepository items,
      VideoProjectRepository projects,
      VoiceGenerationService voiceGeneration,
      VideoProjectBackgroundService backgrounds,
      SubtitleService subtitles,
      VideoRenderService renderer,
      WeeklyBatchService batchService) {
    this.executor = executor;
    this.batches = batches;
    this.items = items;
    this.projects = projects;
    this.voiceGeneration = voiceGeneration;
    this.backgrounds = backgrounds;
    this.subtitles = subtitles;
    this.renderer = renderer;
    this.batchService = batchService;
  }

  public void submit(Long batchId) {
    executor.execute(() -> process(batchId));
  }

  void process(Long batchId) {
    List<Long> itemIds = items.findAllByBatchIdOrderBySequenceOrderAsc(batchId).stream()
        .map(WeeklyBatchItem::getId).toList();
    for (Long itemId : itemIds) {
      WeeklyBatch batch = batches.findById(batchId).orElse(null);
      if (batch == null || batch.isCancelRequested()) break;
      WeeklyBatchItem item = items.findById(itemId).orElse(null);
      if (item == null || item.getStatus() != WeeklyBatchItemStatus.QUEUED) continue;
      processItem(itemId);
      batchService.recalculate(batchId);
    }
    batchService.recalculate(batchId);
  }

  private void processItem(Long itemId) {
    WeeklyBatchItem item = items.findById(itemId).orElseThrow();
    Long projectId = item.getProject().getId();
    String stage = "Narration generation";
    try {
      setStatus(itemId, WeeklyBatchItemStatus.GENERATING_VOICE);
      voiceGeneration.generateVoice(projectId, item.getSelectedVoice());

      stage = "Background preparation";
      setStatus(itemId, WeeklyBatchItemStatus.PREPARING_BACKGROUNDS);
      if (backgrounds.autoSelectBackgrounds(projectId).backgrounds().isEmpty()) {
        throw new IllegalStateException("No usable background assets are available");
      }

      stage = "Subtitle generation";
      setStatus(itemId, WeeklyBatchItemStatus.GENERATING_SUBTITLES);
      subtitles.generateSubtitles(projectId);

      stage = "FFmpeg render";
      setStatus(itemId, WeeklyBatchItemStatus.RENDERING);
      GeneratedVideoResponse generated = renderer.renderProject(projectId, true);

      item = items.findById(itemId).orElseThrow();
      item.setGeneratedVideoId(generated.id());
      item.setFailureReason(null);
      item.setStatus(WeeklyBatchItemStatus.COMPLETED);
      items.save(item);
      VideoProject project = projects.findById(projectId).orElseThrow();
      project.setStatus(ProjectStatus.COMPLETED);
      projects.save(project);
    } catch (RuntimeException exception) {
      LOGGER.error("Weekly batch item {} failed during {}", itemId, stage, exception);
      item = items.findById(itemId).orElseThrow();
      item.setStatus(WeeklyBatchItemStatus.FAILED);
      item.setFailureReason(stage + " failed");
      items.save(item);
      projects.findById(projectId).ifPresent(project -> {
        project.setStatus(ProjectStatus.FAILED);
        projects.save(project);
      });
    }
  }

  private void setStatus(Long itemId, WeeklyBatchItemStatus status) {
    WeeklyBatchItem item = items.findById(itemId).orElseThrow();
    item.setStatus(status);
    item.setFailureReason(null);
    items.save(item);
  }

  @Override
  public void run(ApplicationArguments args) {
    for (WeeklyBatch batch : batches.findAll()) {
      if (batch.getStatus() != WeeklyBatchStatus.PROCESSING) continue;
      for (WeeklyBatchItem item : items.findAllByBatchIdOrderBySequenceOrderAsc(batch.getId())) {
        if (switch (item.getStatus()) {
          case GENERATING_VOICE, PREPARING_BACKGROUNDS, GENERATING_SUBTITLES, RENDERING -> true;
          default -> false;
        }) {
          item.setStatus(WeeklyBatchItemStatus.FAILED);
          item.setFailureReason("Processing was interrupted by a backend restart");
          items.save(item);
        }
      }
      batch.setStatus(WeeklyBatchStatus.PARTIAL);
      batches.save(batch);
      batchService.recalculate(batch.getId());
    }
  }
}
