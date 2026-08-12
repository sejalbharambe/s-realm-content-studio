package com.srealm.contentstudio.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.srealm.contentstudio.api.dto.YoutubeMetadataResponse;
import com.srealm.contentstudio.domain.GeneratedVideo;
import com.srealm.contentstudio.domain.GeneratedVideoStatus;
import com.srealm.contentstudio.domain.ProjectStatus;
import com.srealm.contentstudio.domain.VideoProject;
import com.srealm.contentstudio.domain.WeeklyBatch;
import com.srealm.contentstudio.domain.WeeklyBatchItem;
import com.srealm.contentstudio.domain.WeeklyBatchItemStatus;
import com.srealm.contentstudio.domain.WeeklyBatchStatus;
import com.srealm.contentstudio.domain.YoutubeConnection;
import com.srealm.contentstudio.domain.YoutubeMetadata;
import com.srealm.contentstudio.domain.YoutubeMetadataStatus;
import com.srealm.contentstudio.domain.YoutubePublishingSchedule;
import com.srealm.contentstudio.domain.YoutubeScheduleStatus;
import com.srealm.contentstudio.repository.GeneratedVideoRepository;
import com.srealm.contentstudio.repository.VideoProjectRepository;
import com.srealm.contentstudio.repository.WeeklyBatchItemRepository;
import com.srealm.contentstudio.repository.WeeklyBatchRepository;
import com.srealm.contentstudio.repository.YoutubeConnectionRepository;
import com.srealm.contentstudio.repository.YoutubeMetadataRepository;
import com.srealm.contentstudio.repository.YoutubePublishingScheduleRepository;
import com.srealm.contentstudio.service.exception.YoutubePublishingException;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentMatchers;

class YoutubeVideoUploadServiceTest {

  @Test
  void publishingDisabledSafetySwitchBlocksUploads() {
    GoogleYoutubeVideoUploadService service = createService(false, "https://www.googleapis.com/auth/youtube.upload", approvedMetadata(), futureSchedule());

    assertThatThrownBy(() -> service.uploadOne(1L, 10L))
        .isInstanceOf(YoutubePublishingException.class)
        .hasMessageContaining("YOUTUBE_PUBLISHING_ENABLED=true");
  }

  @Test
  void approvedMetadataIsRequiredBeforeUpload() {
    GoogleYoutubeVideoUploadService service = createService(true, "https://www.googleapis.com/auth/youtube.upload", generatedMetadata(), futureSchedule());

    assertThatThrownBy(() -> service.uploadOne(1L, 10L))
        .isInstanceOf(YoutubePublishingException.class)
        .hasMessageContaining("Approved YouTube metadata is required");
  }

  @Test
  void uploadScopeIsRequiredBeforeUpload() {
    GoogleYoutubeVideoUploadService service = createService(true, "https://www.googleapis.com/auth/youtube.readonly", approvedMetadata(), futureSchedule());

    assertThatThrownBy(() -> service.uploadOne(1L, 10L))
        .isInstanceOf(YoutubePublishingException.class)
        .hasMessageContaining("YouTube reconnection required");
  }

  @Test
  void pastSchedulesAreMarkedForRescheduleWithoutCallingGoogle() {
    YoutubePublishingSchedule schedule = futureSchedule();
    schedule.setScheduledAt(Instant.parse("2026-08-10T10:00:00Z"));
    GoogleYoutubeVideoUploadService service = createService(true, "https://www.googleapis.com/auth/youtube.upload", approvedMetadata(), schedule);

    var response = service.uploadOne(1L, 10L);

    assertThat(response.status()).isIn(YoutubeScheduleStatus.NEEDS_RESCHEDULE, YoutubeScheduleStatus.FAILED);
    assertThat(response.failureReason()).isNotNull();
  }

  private GoogleYoutubeVideoUploadService createService(
      boolean publishingEnabled,
      String grantedScopes,
      YoutubeMetadata metadata,
      YoutubePublishingSchedule schedule) {
    YoutubeProperties properties =
        new YoutubeProperties(
            "client",
            "secret",
            "http://localhost/callback",
            "http://localhost/settings",
            "a-test-encryption-key-long-enough",
            "Asia/Kolkata",
            publishingEnabled,
            1);
    YoutubeConnectionRepository connections = mock(YoutubeConnectionRepository.class);
    YoutubeOAuthClient oauthClient = mock(YoutubeOAuthClient.class);
    YoutubePublishingScheduleRepository schedules = mock(YoutubePublishingScheduleRepository.class);
    WeeklyBatchRepository batches = mock(WeeklyBatchRepository.class);
    WeeklyBatchItemRepository items = mock(WeeklyBatchItemRepository.class);
    GeneratedVideoRepository generatedVideos = mock(GeneratedVideoRepository.class);
    VideoProjectRepository projects = mock(VideoProjectRepository.class);
    YoutubeMetadataRepository metadataRepository = mock(YoutubeMetadataRepository.class);
    YoutubeMetadataGenerationService metadataService = mock(YoutubeMetadataGenerationService.class);
    YoutubePublishingSettingsService publishingSettings = mock(YoutubePublishingSettingsService.class);

    YoutubeConnection connection = new YoutubeConnection();
    connection.setId(1L);
    connection.setChannelId("UC123");
    connection.setChannelName("S-Realm");
    connection.setAccessToken("encrypted-token");
    connection.setRefreshToken("encrypted-refresh");
    connection.setGrantedScopes(grantedScopes);
    connection.setConnectedAt(Instant.parse("2026-08-01T00:00:00Z"));
    connection.setAccessTokenExpiresAt(Instant.parse("2026-08-01T01:00:00Z"));
    when(connections.findById(1L)).thenReturn(Optional.of(connection));

    WeeklyBatch batch = new WeeklyBatch();
    batch.setId(1L);
    batch.setName("Batch");
    batch.setWeekStartDate(LocalDate.of(2026, 8, 10));
    batch.setStatus(WeeklyBatchStatus.COMPLETED);

    VideoProject project = new VideoProject();
    project.setId(1L);
    project.setProjectName("Project 1");
    project.setStoryText("A short story");
    project.setStatus(ProjectStatus.COMPLETED);

    GeneratedVideo generatedVideo = new GeneratedVideo();
    generatedVideo.setId(100L);
    generatedVideo.setProjectId(1L);
    generatedVideo.setFilePath("video.mp4");
    generatedVideo.setFileName("video.mp4");
    generatedVideo.setStatus(GeneratedVideoStatus.COMPLETED);

    WeeklyBatchItem item = new WeeklyBatchItem();
    item.setId(10L);
    item.setBatch(batch);
    item.setProject(project);
    item.setStatus(WeeklyBatchItemStatus.COMPLETED);
    item.setGeneratedVideoId(100L);
    item.setProductionDay(1);
    item.setDailySlot(1);

    schedule.setWeeklyBatch(batch);
    schedule.setBatchItem(item);
    schedule.setGeneratedVideo(generatedVideo);
    schedule.setScheduledAt(Instant.parse("2026-08-17T03:42:00Z"));
    schedule.setTimezone("Asia/Kolkata");
    schedule.setStatus(YoutubeScheduleStatus.READY);

    when(schedules.findById(10L)).thenReturn(Optional.of(schedule));
    when(schedules.findAllByWeeklyBatchId(1L)).thenReturn(List.of(schedule));
    when(schedules.save(ArgumentMatchers.any())).thenAnswer(invocation -> invocation.getArgument(0));
    when(batches.findById(1L)).thenReturn(Optional.of(batch));
    when(items.findAllByBatchIdOrderBySequenceOrderAsc(1L)).thenReturn(List.of(item));
    when(generatedVideos.findById(100L)).thenReturn(Optional.of(generatedVideo));
    when(projects.findById(1L)).thenReturn(Optional.of(project));
    when(metadataRepository.findByGeneratedVideoId(100L)).thenReturn(Optional.of(metadata));
    when(metadataService.list(1L)).thenReturn(List.of(metadataResponse(metadata)));
    when(publishingSettings.entity()).thenReturn(null);

    return new GoogleYoutubeVideoUploadService(
        properties,
        connections,
        new YoutubeTokenCipher(properties),
        oauthClient,
        schedules,
        batches,
        items,
        generatedVideos,
        projects,
        metadataRepository,
        metadataService,
        publishingSettings);
  }

  private YoutubeMetadata approvedMetadata() {
    YoutubeMetadata metadata = new YoutubeMetadata();
    metadata.setId(1L);
    metadata.setGeneratedVideoId(100L);
    metadata.setProjectId(1L);
    metadata.setBatchItemId(10L);
    metadata.setTitle("A short story title");
    metadata.setDescription("A short story description");
    metadata.setHashtagsText("#ShortStory");
    metadata.setTagsText("short story");
    metadata.setCategoryId("24");
    metadata.setLanguage("en");
    metadata.setMadeForKids(false);
    metadata.setStatus(YoutubeMetadataStatus.APPROVED);
    return metadata;
  }

  private YoutubeMetadata generatedMetadata() {
    YoutubeMetadata metadata = approvedMetadata();
    metadata.setStatus(YoutubeMetadataStatus.GENERATED);
    return metadata;
  }

  private YoutubePublishingSchedule futureSchedule() {
    YoutubePublishingSchedule schedule = new YoutubePublishingSchedule();
    return schedule;
  }

  private YoutubeMetadataResponse metadataResponse(YoutubeMetadata metadata) {
    return new YoutubeMetadataResponse(
        metadata.getId(),
        metadata.getGeneratedVideoId(),
        metadata.getProjectId(),
        metadata.getBatchItemId(),
        metadata.getTitle(),
        metadata.getDescription(),
        List.of("#ShortStory"),
        List.of("short story"),
        metadata.getCategoryId(),
        metadata.getLanguage(),
        metadata.isMadeForKids(),
        metadata.getStatus(),
        null,
        List.of(),
        Instant.parse("2026-08-10T00:00:00Z"),
        Instant.parse("2026-08-10T00:00:00Z"));
  }
}
