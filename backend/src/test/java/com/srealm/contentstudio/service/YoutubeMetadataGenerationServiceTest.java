package com.srealm.contentstudio.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.srealm.contentstudio.api.dto.YoutubeMetadataResponse;
import com.srealm.contentstudio.domain.GeneratedVideo;
import com.srealm.contentstudio.domain.ProjectStatus;
import com.srealm.contentstudio.domain.VideoProject;
import com.srealm.contentstudio.domain.WeeklyBatch;
import com.srealm.contentstudio.domain.WeeklyBatchItem;
import com.srealm.contentstudio.domain.WeeklyBatchItemStatus;
import com.srealm.contentstudio.domain.WeeklyBatchStatus;
import com.srealm.contentstudio.domain.YoutubeMetadata;
import com.srealm.contentstudio.domain.YoutubeMetadataStatus;
import com.srealm.contentstudio.domain.YoutubePublishingSettings;
import com.srealm.contentstudio.repository.GeneratedVideoRepository;
import com.srealm.contentstudio.repository.VideoProjectRepository;
import com.srealm.contentstudio.repository.WeeklyBatchItemRepository;
import com.srealm.contentstudio.repository.WeeklyBatchRepository;
import com.srealm.contentstudio.repository.YoutubeMetadataRepository;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;

class YoutubeMetadataGenerationServiceTest {

  @Test
  void fallsBackWithoutAiProviderAndKeepsMetadataUsable() {
    TestHarness harness = new TestHarness(null);

    List<YoutubeMetadataResponse> responses = harness.service.generateBatch(1L);

    assertThat(responses).hasSize(2);
    YoutubeMetadataResponse first = responses.get(0);
    assertThat(first.title()).isNotBlank();
    assertThat(first.title().length()).isLessThanOrEqualTo(100);
    assertThat(first.description()).isNotBlank();
    assertThat(first.hashtags()).isNotEmpty();
    assertThat(first.tags()).isNotEmpty();
    assertThat(first.categoryId()).isEqualTo("24");
    assertThat(first.language()).isEqualTo("en");
    assertThat(first.madeForKids()).isFalse();
    assertThat(first.status()).isIn(YoutubeMetadataStatus.GENERATED, YoutubeMetadataStatus.NEEDS_REVIEW);
  }

  @Test
  void oneFailureMarksOnlyThatEntryNeedsReview() {
    YoutubeMetadataAiProvider provider = mock(YoutubeMetadataAiProvider.class);
    when(provider.generate(any())).thenAnswer(invocation -> {
      YoutubeMetadataGenerationContext context = invocation.getArgument(0);
      if (context.sequenceOrder() == 2) {
        throw new IllegalStateException("provider unavailable");
      }
      return new YoutubeMetadataDraft(
          "A Quiet Moment Before Everything Changed",
          "A gentle story about a small choice that changes everything.",
          List.of("#ShortStory", "#StoryTime", "#LifeLesson"),
          List.of("short story", "life lesson"),
          "24",
          "en",
          false);
    });

    TestHarness harness = new TestHarness(provider);
    List<YoutubeMetadataResponse> responses = harness.service.generateBatch(1L);

    assertThat(responses).hasSize(2);
    assertThat(responses.get(0).status()).isEqualTo(YoutubeMetadataStatus.GENERATED);
    assertThat(responses.get(1).status()).isEqualTo(YoutubeMetadataStatus.NEEDS_REVIEW);
    assertThat(harness.metadataStore).hasSize(2);
  }

  private static final class TestHarness {
    final WeeklyBatchRepository batches = mock(WeeklyBatchRepository.class);
    final WeeklyBatchItemRepository items = mock(WeeklyBatchItemRepository.class);
    final GeneratedVideoRepository generatedVideos = mock(GeneratedVideoRepository.class);
    final VideoProjectRepository projects = mock(VideoProjectRepository.class);
    final YoutubeMetadataRepository metadataRepository = mock(YoutubeMetadataRepository.class);
    final YoutubePublishingSettingsService settingsService = mock(YoutubePublishingSettingsService.class);
    final YoutubeMetadataValidationService validationService = new YoutubeMetadataValidationService();
    final Map<Long, YoutubeMetadata> metadataStore = new HashMap<>();
    final AtomicLong ids = new AtomicLong(1L);
    final YoutubeMetadataGenerationService service;

    TestHarness(YoutubeMetadataAiProvider provider) {
      ObjectProvider<YoutubeMetadataAiProvider> providerFactory = mock(ObjectProvider.class);
      when(providerFactory.getIfAvailable()).thenReturn(provider);
      when(settingsService.entity()).thenReturn(settings());
      when(batches.findById(1L)).thenReturn(Optional.of(batch()));
      when(items.findAllByBatchIdOrderBySequenceOrderAsc(1L)).thenReturn(items());
      when(items.findById(any())).thenAnswer(invocation -> items().stream().filter(item -> item.getId().equals(invocation.getArgument(0))).findFirst());
      when(generatedVideos.findById(any())).thenAnswer(invocation -> Optional.of(generatedVideo(((Long) invocation.getArgument(0)) - 100L)));
      when(projects.findById(any())).thenAnswer(invocation -> Optional.of(project(((Long) invocation.getArgument(0)) - 200L)));
      when(metadataRepository.findByGeneratedVideoId(any())).thenAnswer(invocation -> Optional.ofNullable(metadataStore.values().stream().filter(value -> value.getGeneratedVideoId().equals(invocation.getArgument(0))).findFirst().orElse(null)));
      when(metadataRepository.findById(any())).thenAnswer(invocation -> Optional.ofNullable(metadataStore.get(invocation.getArgument(0))));
      when(metadataRepository.findAllByBatchItemIdIn(any())).thenAnswer(invocation -> new ArrayList<>(metadataStore.values()));
      when(metadataRepository.save(any())).thenAnswer(invocation -> {
        YoutubeMetadata value = invocation.getArgument(0);
        if (value.getId() == null) {
          value.setId(ids.getAndIncrement());
        }
        metadataStore.put(value.getId(), value);
        return value;
      });
      service = new YoutubeMetadataGenerationService(
          batches, items, generatedVideos, projects, metadataRepository, settingsService, validationService, providerFactory);
    }

    private WeeklyBatch batch() {
      WeeklyBatch batch = new WeeklyBatch();
      batch.setId(1L);
      batch.setName("Week One");
      batch.setWeekStartDate(java.time.LocalDate.of(2026, 8, 10));
      batch.setStatus(WeeklyBatchStatus.COMPLETED);
      return batch;
    }

    private List<WeeklyBatchItem> items() {
      return List.of(item(1L, 101L, 201L, "A boy found a golden feather in the rain."),
          item(2L, 102L, 202L, "A girl waited each night for her father to return."));
    }

    private WeeklyBatchItem item(Long itemId, Long videoId, Long projectId, String story) {
      WeeklyBatchItem item = new WeeklyBatchItem();
      item.setId(itemId);
      item.setBatch(batch());
      item.setSequenceOrder(itemId.intValue());
      item.setProductionDay(1);
      item.setDailySlot(itemId.intValue());
      item.setStatus(WeeklyBatchItemStatus.COMPLETED);
      item.setGeneratedVideoId(videoId);
      item.setSelectedVoice("voice");
      VideoProject project = project(projectId - 200L, story);
      item.setProject(project);
      return item;
    }

    private GeneratedVideo generatedVideo(Long index) {
      GeneratedVideo video = new GeneratedVideo();
      video.setId(100L + index);
      video.setProjectId(200L + index);
      video.setFilePath("video-" + index + ".mp4");
      video.setFileName("video-" + index + ".mp4");
      video.setStatus(com.srealm.contentstudio.domain.GeneratedVideoStatus.COMPLETED);
      return video;
    }

    private VideoProject project(Long index) {
      return project(index, "Story " + index);
    }

    private VideoProject project(Long index, String story) {
      VideoProject project = new VideoProject();
      project.setId(200L + index);
      project.setProjectName("Project " + index);
      project.setStoryText(story);
      project.setStatus(ProjectStatus.COMPLETED);
      return project;
    }

    private YoutubePublishingSettings settings() {
      YoutubePublishingSettings settings = new YoutubePublishingSettings();
      settings.setDefaultCategoryId("24");
      settings.setDefaultLanguage("en");
      settings.setDefaultMadeForKids(false);
      settings.setBrandName("S-Realm Visuals");
      return settings;
    }
  }
}
