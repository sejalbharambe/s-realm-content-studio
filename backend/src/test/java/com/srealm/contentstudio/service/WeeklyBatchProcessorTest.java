package com.srealm.contentstudio.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.when;

import com.srealm.contentstudio.api.dto.GeneratedVideoResponse;
import com.srealm.contentstudio.api.dto.ProjectBackgroundsResponse;
import com.srealm.contentstudio.api.dto.VideoProjectBackgroundResponse;
import com.srealm.contentstudio.domain.VideoProject;
import com.srealm.contentstudio.domain.WeeklyBatch;
import com.srealm.contentstudio.domain.WeeklyBatchItem;
import com.srealm.contentstudio.domain.WeeklyBatchItemStatus;
import com.srealm.contentstudio.domain.WeeklyBatchStatus;
import com.srealm.contentstudio.repository.VideoProjectRepository;
import com.srealm.contentstudio.repository.WeeklyBatchItemRepository;
import com.srealm.contentstudio.repository.WeeklyBatchRepository;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

class WeeklyBatchProcessorTest {
  @Test
  void processesSequentiallyAndContinuesAfterOneFailure() {
    WeeklyBatchRepository batches = mock(WeeklyBatchRepository.class);
    WeeklyBatchItemRepository items = mock(WeeklyBatchItemRepository.class);
    VideoProjectRepository projects = mock(VideoProjectRepository.class);
    VoiceGenerationService voice = mock(VoiceGenerationService.class);
    VideoProjectBackgroundService backgrounds = mock(VideoProjectBackgroundService.class);
    SubtitleService subtitles = mock(SubtitleService.class);
    VideoRenderService renderer = mock(VideoRenderService.class);
    WeeklyBatchService service = mock(WeeklyBatchService.class);
    WeeklyBatch batch = batch();
    WeeklyBatchItem first = item(1L, 101L);
    WeeklyBatchItem second = item(2L, 102L);
    Map<Long, WeeklyBatchItem> byId = Map.of(1L, first, 2L, second);
    when(batches.findById(9L)).thenReturn(Optional.of(batch));
    when(items.findAllByBatchIdOrderBySequenceOrderAsc(9L)).thenReturn(List.of(first, second));
    when(items.findById(any())).thenAnswer(invocation -> Optional.ofNullable(byId.get(invocation.getArgument(0))));
    when(items.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
    when(projects.findById(101L)).thenReturn(Optional.of(first.getProject()));
    when(projects.findById(102L)).thenReturn(Optional.of(second.getProject()));
    doThrow(new IllegalStateException("voice failed")).when(voice).generateVoice(101L, "voice");
    ProjectBackgroundsResponse selected = mock(ProjectBackgroundsResponse.class);
    when(selected.backgrounds()).thenReturn(List.of(mock(VideoProjectBackgroundResponse.class)));
    when(backgrounds.autoSelectBackgrounds(102L)).thenReturn(selected);
    GeneratedVideoResponse generated = mock(GeneratedVideoResponse.class);
    when(generated.id()).thenReturn(77L);
    when(renderer.renderProject(102L, true)).thenReturn(generated);

    WeeklyBatchProcessor processor = new WeeklyBatchProcessor(
        Runnable::run, batches, items, projects, voice, backgrounds, subtitles, renderer, service);
    processor.process(9L);

    InOrder order = inOrder(voice);
    order.verify(voice).generateVoice(101L, "voice");
    order.verify(voice).generateVoice(102L, "voice");
    assertThat(first.getStatus()).isEqualTo(WeeklyBatchItemStatus.FAILED);
    assertThat(second.getStatus()).isEqualTo(WeeklyBatchItemStatus.COMPLETED);
    assertThat(second.getGeneratedVideoId()).isEqualTo(77L);
    verify(service, times(3)).recalculate(9L);
  }

  @Test
  void restartMarksOnlyInterruptedWorkFailedAndKeepsQueuedWork() {
    WeeklyBatchRepository batches = mock(WeeklyBatchRepository.class);
    WeeklyBatchItemRepository items = mock(WeeklyBatchItemRepository.class);
    WeeklyBatch batch = batch();
    WeeklyBatchItem active = item(1L, 101L); active.setStatus(WeeklyBatchItemStatus.RENDERING);
    WeeklyBatchItem queued = item(2L, 102L);
    when(batches.findAll()).thenReturn(List.of(batch));
    when(items.findAllByBatchIdOrderBySequenceOrderAsc(9L)).thenReturn(List.of(active, queued));
    WeeklyBatchService service = mock(WeeklyBatchService.class);
    WeeklyBatchProcessor processor = new WeeklyBatchProcessor(
        Runnable::run, batches, items, mock(VideoProjectRepository.class),
        mock(VoiceGenerationService.class), mock(VideoProjectBackgroundService.class),
        mock(SubtitleService.class), mock(VideoRenderService.class), service);

    processor.run(null);

    assertThat(active.getStatus()).isEqualTo(WeeklyBatchItemStatus.FAILED);
    assertThat(active.getFailureReason()).contains("restart");
    assertThat(queued.getStatus()).isEqualTo(WeeklyBatchItemStatus.QUEUED);
    assertThat(batch.getStatus()).isEqualTo(WeeklyBatchStatus.PARTIAL);
    verify(service).recalculate(9L);
  }

  @Test
  void localConcurrencyDefaultsToOne() {
    assertThat(new BatchProcessingProperties().getConcurrency()).isEqualTo(1);
  }

  private WeeklyBatch batch() {
    WeeklyBatch batch = new WeeklyBatch(); batch.setId(9L); batch.setStatus(WeeklyBatchStatus.PROCESSING);
    return batch;
  }
  private WeeklyBatchItem item(Long id, Long projectId) {
    VideoProject project = new VideoProject(); project.setId(projectId); project.setProjectName("Video"); project.setStoryText("Story");
    WeeklyBatchItem item = new WeeklyBatchItem(); item.setId(id); item.setProject(project); item.setStatus(WeeklyBatchItemStatus.QUEUED); item.setSelectedVoice("voice");
    return item;
  }
}
