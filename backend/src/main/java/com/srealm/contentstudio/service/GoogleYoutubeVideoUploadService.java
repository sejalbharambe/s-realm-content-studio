package com.srealm.contentstudio.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.srealm.contentstudio.api.dto.YoutubeMetadataResponse;
import com.srealm.contentstudio.api.dto.YoutubeScheduleResponse;
import com.srealm.contentstudio.domain.GeneratedVideo;
import com.srealm.contentstudio.domain.ProjectAudioSettings;
import com.srealm.contentstudio.domain.VideoProject;
import com.srealm.contentstudio.domain.WeeklyBatchItem;
import com.srealm.contentstudio.domain.YoutubeConnection;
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
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class GoogleYoutubeVideoUploadService implements YoutubeVideoUploadService {

  private static final String UPLOAD_SCOPE = "https://www.googleapis.com/auth/youtube.upload";
  private static final int CHUNK_SIZE = 256 * 1024;
  private static final Duration MAX_BACKOFF = Duration.ofSeconds(30);
  private final YoutubeProperties properties;
  private final YoutubeConnectionRepository connections;
  private final YoutubeTokenCipher cipher;
  private final YoutubeOAuthClient oauthClient;
  private final YoutubePublishingScheduleRepository schedules;
  private final WeeklyBatchRepository batches;
  private final WeeklyBatchItemRepository items;
  private final GeneratedVideoRepository generatedVideos;
  private final VideoProjectRepository projects;
  private final YoutubeMetadataRepository metadataRepository;
  private final YoutubeMetadataGenerationService metadataService;
  private final YoutubePublishingSettingsService publishingSettings;
  private final ObjectMapper mapper = new ObjectMapper();
  private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(30)).build();

  public GoogleYoutubeVideoUploadService(
      YoutubeProperties properties,
      YoutubeConnectionRepository connections,
      YoutubeTokenCipher cipher,
      YoutubeOAuthClient oauthClient,
      YoutubePublishingScheduleRepository schedules,
      WeeklyBatchRepository batches,
      WeeklyBatchItemRepository items,
      GeneratedVideoRepository generatedVideos,
      VideoProjectRepository projects,
      YoutubeMetadataRepository metadataRepository,
      YoutubeMetadataGenerationService metadataService,
      YoutubePublishingSettingsService publishingSettings) {
    this.properties = properties;
    this.connections = connections;
    this.cipher = cipher;
    this.oauthClient = oauthClient;
    this.schedules = schedules;
    this.batches = batches;
    this.items = items;
    this.generatedVideos = generatedVideos;
    this.projects = projects;
    this.metadataRepository = metadataRepository;
    this.metadataService = metadataService;
    this.publishingSettings = publishingSettings;
  }

  @Override
  @Transactional
  public YoutubeScheduleResponse uploadOne(Long batchId, Long scheduleId) {
    requireEnabled();
    YoutubePublishingSchedule schedule = schedule(batchId, scheduleId);
    return upload(schedule, false);
  }

  @Override
  @Transactional
  public List<YoutubeScheduleResponse> uploadWeek(Long batchId) {
    requireEnabled();
    List<YoutubePublishingSchedule> week = schedules.findAllByWeeklyBatchId(batchId).stream()
        .sorted(Comparator.comparing((YoutubePublishingSchedule s) -> s.getBatchItem().getProductionDay()).thenComparing(s -> s.getBatchItem().getDailySlot()))
        .toList();
    for (YoutubePublishingSchedule schedule : week) {
      if (eligible(schedule)) {
        try {
          upload(schedule, false);
        } catch (RuntimeException exception) {
          markFailed(schedule, exception.getMessage());
        }
      }
    }
    return list(batchId);
  }

  @Override
  @Transactional
  public List<YoutubeScheduleResponse> retryFailed(Long batchId) {
    requireEnabled();
    List<YoutubePublishingSchedule> failed = schedules.findAllByWeeklyBatchId(batchId).stream()
        .filter(schedule -> schedule.getStatus() == YoutubeScheduleStatus.FAILED || schedule.getStatus() == YoutubeScheduleStatus.NEEDS_RESCHEDULE)
        .toList();
    for (YoutubePublishingSchedule schedule : failed) {
      upload(schedule, true);
    }
    return list(batchId);
  }

  @Override
  @Transactional
  public List<YoutubeScheduleResponse> refreshStatus(Long batchId) {
    requireEnabled();
    for (YoutubePublishingSchedule schedule : schedules.findAllByWeeklyBatchId(batchId)) {
      if (schedule.getYoutubeVideoId() == null) {
        continue;
      }
      try {
        reconcile(schedule);
      } catch (RuntimeException exception) {
        schedule.setLastAttemptAt(Instant.now());
        schedule.setFailureReason(safeMessage(exception));
        schedules.save(schedule);
      }
    }
    return list(batchId);
  }

  private YoutubeScheduleResponse upload(YoutubePublishingSchedule schedule, boolean retry) {
    validatePreconditions(schedule);
    YoutubeConnection connection = connection();
    if (!hasUploadScope(connection)) {
      throw new YoutubePublishingException("YouTube reconnection required to enable publishing");
    }
    if (schedule.getYoutubeVideoId() != null) {
      reconcile(schedule);
      return response(schedule);
    }
    if (schedule.getScheduledAt().isBefore(Instant.now())) {
      schedule.setStatus(YoutubeScheduleStatus.NEEDS_RESCHEDULE);
      schedule.setFailureReason("Scheduled time is in the past. Please choose a new future time.");
      schedules.save(schedule);
      return response(schedule);
    }

    if (schedule.getUploadStartedAt() == null) {
      schedule.setUploadStartedAt(Instant.now());
    }
    schedule.setLastAttemptAt(Instant.now());
    schedule.setStatus(YoutubeScheduleStatus.UPLOADING);
    schedules.save(schedule);

    YoutubeMetadataResponse metadata = metadata(schedule);
    GeneratedVideo video = schedule.getGeneratedVideo();
    Path file = Path.of(video.getFilePath());
    if (!Files.exists(file) || !Files.isReadable(file)) {
      markFailed(schedule, "Generated video file is missing or unreadable");
      return response(schedule);
    }

    refreshAccessTokenIfNeeded(connection);
    String accessToken = decrypt(connection.getAccessToken());
    String uploadUrl = schedule.getUploadSessionUri();
    long totalBytes = video.getFileSize() != null ? video.getFileSize() : file.toFile().length();
    schedule.setUploadTotalBytes(totalBytes);
    try {
      if (uploadUrl == null || uploadUrl.isBlank()) {
        uploadUrl = initiateSession(accessToken, metadata, schedule, totalBytes);
        schedule.setUploadSessionUri(uploadUrl);
        schedules.save(schedule);
      }
      UploadOutcome outcome = uploadChunks(schedule, accessToken, file, uploadUrl, totalBytes);
      schedule.setYoutubeVideoId(outcome.youtubeVideoId());
      schedule.setUploadedAt(Instant.now());
      schedule.setUploadBytesUploaded(totalBytes);
      schedule.setUploadSessionUri(uploadUrl);
      schedule.setFailureReason(outcome.warning());
      schedule.setStatus(outcome.scheduled() ? YoutubeScheduleStatus.SCHEDULED : YoutubeScheduleStatus.UPLOADED);
      schedules.save(schedule);
      if (outcome.warning() != null && !outcome.warning().isBlank()) {
        schedule.setFailureReason(outcome.warning());
      }
      schedules.save(schedule);
      return response(schedule);
    } catch (PermanentUploadException exception) {
      markFailed(schedule, exception.getMessage());
      return response(schedule);
    }
  }

  private UploadOutcome uploadChunks(
      YoutubePublishingSchedule schedule, String accessToken, Path file, String uploadUrl, long totalBytes) {
    byte[] bytes;
    try {
      bytes = Files.readAllBytes(file);
    } catch (IOException exception) {
      throw new PermanentUploadException("Unable to read generated video file", exception);
    }

    long uploaded = schedule.getUploadBytesUploaded() == null ? 0L : schedule.getUploadBytesUploaded();
    int attempts = 0;
    while (uploaded < totalBytes) {
      long end = Math.min(totalBytes - 1, uploaded + CHUNK_SIZE - 1);
      byte[] chunk = slice(bytes, (int) uploaded, (int) (end + 1));
      HttpRequest request = HttpRequest.newBuilder()
          .uri(URI.create(uploadUrl))
          .header("Authorization", "Bearer " + accessToken)
          .header("Content-Length", String.valueOf(chunk.length))
          .header("Content-Range", "bytes " + uploaded + "-" + end + "/" + totalBytes)
          .PUT(HttpRequest.BodyPublishers.ofByteArray(chunk))
          .build();
      HttpResponse<byte[]> response = send(request);
      int status = response.statusCode();
      if (status == 201) {
        JsonNode body = parse(response.body());
        return new UploadOutcome(body.path("id").asText(), scheduledWarning(body, schedule), true);
      }
      if (status == 308) {
        uploaded = parseRange(response.headers().firstValue("Range").orElse(null)).orElse(end + 1);
        schedule.setUploadBytesUploaded(uploaded);
        schedules.save(schedule);
        continue;
      }
      if (status == 401 && refreshAccessTokenIfNeeded(connection())) {
        accessToken = decrypt(connection().getAccessToken());
        continue;
      }
      if (isRetriable(status)) {
        attempts++;
        sleepBackoff(attempts);
        uploaded = resumeOffset(uploadUrl, accessToken, totalBytes);
        schedule.setUploadBytesUploaded(uploaded);
        schedules.save(schedule);
        continue;
      }
      throw new PermanentUploadException("YouTube upload failed with HTTP " + status + sanitize(response.body()));
    }
    throw new PermanentUploadException("YouTube upload completed without a final response");
  }

  private long resumeOffset(String uploadUrl, String accessToken, long totalBytes) {
    HttpRequest request = HttpRequest.newBuilder()
        .uri(URI.create(uploadUrl))
        .header("Authorization", "Bearer " + accessToken)
        .header("Content-Length", "0")
        .header("Content-Range", "bytes */" + totalBytes)
        .PUT(HttpRequest.BodyPublishers.noBody())
        .build();
    HttpResponse<byte[]> response = send(request);
    if (response.statusCode() == 308) {
      return parseRange(response.headers().firstValue("Range").orElse(null)).map(value -> value + 1).orElse(0L);
    }
    if (response.statusCode() == 201) {
      return totalBytes;
    }
    throw new PermanentUploadException("Unable to resume YouTube upload");
  }

  private String initiateSession(String accessToken, YoutubeMetadataResponse metadata, YoutubePublishingSchedule schedule, long totalBytes) {
    String publishAt = schedule.getScheduledAt().atZone(ZoneId.of(schedule.getTimezone())).toInstant().toString();
    Map<String, Object> body = Map.of(
        "snippet", Map.of(
            "title", metadata.title(),
            "description", descriptionWithHashtags(metadata),
            "tags", metadata.tags(),
            "categoryId", metadata.categoryId(),
            "defaultLanguage", metadata.language()),
        "status", Map.of(
            "privacyStatus", "private",
            "publishAt", publishAt,
            "selfDeclaredMadeForKids", metadata.madeForKids()));
    HttpRequest request = HttpRequest.newBuilder()
        .uri(URI.create("https://www.googleapis.com/upload/youtube/v3/videos?uploadType=resumable&part=snippet,status"))
        .header("Authorization", "Bearer " + accessToken)
        .header("Content-Type", "application/json; charset=UTF-8")
        .header("X-Upload-Content-Length", String.valueOf(totalBytes))
        .header("X-Upload-Content-Type", "video/mp4")
        .POST(HttpRequest.BodyPublishers.ofString(writeJson(body)))
        .build();
    HttpResponse<byte[]> response = send(request);
    if (response.statusCode() >= 200 && response.statusCode() < 300) {
      return response.headers().firstValue("Location").orElseThrow(() -> new PermanentUploadException("YouTube did not return a resumable upload URL"));
    }
    throw new PermanentUploadException("Unable to initiate YouTube upload: HTTP " + response.statusCode());
  }

  private void reconcile(YoutubePublishingSchedule schedule) {
    YoutubeConnection connection = connection();
    refreshAccessTokenIfNeeded(connection);
    String accessToken = decrypt(connection.getAccessToken());
    HttpRequest request = HttpRequest.newBuilder()
        .uri(URI.create("https://www.googleapis.com/youtube/v3/videos?part=status&id=" + schedule.getYoutubeVideoId()))
        .header("Authorization", "Bearer " + accessToken)
        .GET()
        .build();
    HttpResponse<byte[]> response = send(request);
      if (response.statusCode() < 200 || response.statusCode() >= 300) {
        throw new YoutubePublishingException("Unable to reconcile YouTube video status");
      }
    JsonNode item = parse(response.body()).path("items").path(0);
    if (item.isMissingNode()) {
      throw new YoutubePublishingException("YouTube video is no longer available");
    }
    String privacy = item.path("status").path("privacyStatus").asText(null);
    if ("public".equalsIgnoreCase(privacy)) {
      schedule.setStatus(YoutubeScheduleStatus.PUBLISHED);
      if (schedule.getPublishedAt() == null) {
        schedule.setPublishedAt(Instant.now());
      }
      schedule.setFailureReason(null);
    } else if ("private".equalsIgnoreCase(privacy) && schedule.getStatus() == YoutubeScheduleStatus.UPLOADED) {
      schedule.setStatus(YoutubeScheduleStatus.SCHEDULED);
    } else if ("private".equalsIgnoreCase(privacy) && schedule.getScheduledAt().isBefore(Instant.now())) {
      schedule.setFailureReason(
          "YouTube API project may require compliance verification before automated public publishing is available.");
    }
    schedules.save(schedule);
  }

  private YoutubeScheduleResponse response(YoutubePublishingSchedule schedule) {
    return YoutubeScheduleResponse.from(schedule, metadata(schedule));
  }

  private YoutubeMetadataResponse metadata(YoutubePublishingSchedule schedule) {
    return metadataRepository.findByGeneratedVideoId(schedule.getGeneratedVideo().getId())
        .map(metadata -> metadataService.list(schedule.getWeeklyBatch().getId()).stream()
            .filter(value -> value.generatedVideoId().equals(schedule.getGeneratedVideo().getId()))
            .findFirst()
            .orElse(null))
        .orElse(null);
  }

  private boolean refreshAccessTokenIfNeeded(YoutubeConnection connection) {
    if (connection.getAccessTokenExpiresAt() != null && connection.getAccessTokenExpiresAt().isAfter(Instant.now().plusSeconds(60))) {
      return false;
    }
    if (connection.getRefreshToken() == null || connection.getRefreshToken().isBlank()) {
      throw new YoutubePublishingException("YouTube access token has expired and no refresh token is available");
    }
    var refreshed = oauthClient.refreshAccessToken(decrypt(connection.getRefreshToken()));
    connection.setAccessToken(cipher.encrypt(refreshed.accessToken()));
    connection.setAccessTokenExpiresAt(Instant.now().plusSeconds(refreshed.expiresInSeconds()));
    if (refreshed.refreshToken() != null && !refreshed.refreshToken().isBlank()) {
      connection.setRefreshToken(cipher.encrypt(refreshed.refreshToken()));
    }
    if (refreshed.scope() != null && !refreshed.scope().isBlank()) {
      connection.setGrantedScopes(refreshed.scope());
    }
    connections.save(connection);
    return true;
  }

  private YoutubeConnection connection() {
    return connections.findById(1L).orElseThrow(() -> new YoutubePublishingException("YouTube is not connected"));
  }

  private boolean hasUploadScope(YoutubeConnection connection) {
    return connection.getGrantedScopes() != null && connection.getGrantedScopes().contains(UPLOAD_SCOPE);
  }

  private void validatePreconditions(YoutubePublishingSchedule schedule) {
    WeeklyBatchItem item = schedule.getBatchItem();
    if (item.getStatus() != com.srealm.contentstudio.domain.WeeklyBatchItemStatus.COMPLETED || item.getGeneratedVideoId() == null) {
      throw new YoutubePublishingException("Generated video is required before publishing");
    }
    GeneratedVideo video = schedule.getGeneratedVideo();
    if (video.getStatus() != com.srealm.contentstudio.domain.GeneratedVideoStatus.COMPLETED) {
      throw new YoutubePublishingException("Generated video must be completed before publishing");
    }
    if (video.getProjectId() == null) {
      throw new YoutubePublishingException("Generated video is missing its project");
    }
    YoutubeMetadataResponse metadata = metadata(schedule);
    if (metadata == null || metadata.status() != YoutubeMetadataStatus.APPROVED) {
      throw new YoutubePublishingException("Approved YouTube metadata is required before uploading");
    }
    VideoProject project = projects.findById(video.getProjectId()).orElseThrow(() -> new YoutubePublishingException("Project not found for generated video"));
    ProjectAudioSettings projectAudio = project.getAudioSettings();
    if (projectAudio != null && (video.getNarrationVolumePercent() != null && !video.getNarrationVolumePercent().equals(projectAudio.getNarrationVolumePercent())
        || video.getOriginalVideoAudioVolumePercent() != null && !video.getOriginalVideoAudioVolumePercent().equals(projectAudio.getOriginalVideoAudioVolumePercent())
        || video.getMuteOriginalVideoAudio() != null && !video.getMuteOriginalVideoAudio().equals(projectAudio.isMuteOriginalVideoAudio()))) {
      throw new YoutubePublishingException("Apply the latest audio changes before uploading");
    }
  }

  private boolean eligible(YoutubePublishingSchedule schedule) {
    return schedule.getStatus() == YoutubeScheduleStatus.READY || schedule.getStatus() == YoutubeScheduleStatus.FAILED || schedule.getStatus() == YoutubeScheduleStatus.NEEDS_RESCHEDULE;
  }

  private void markFailed(YoutubePublishingSchedule schedule, String message) {
    schedule.setStatus(YoutubeScheduleStatus.FAILED);
    schedule.setLastAttemptAt(Instant.now());
    schedule.setFailureReason(safeMessage(message));
    schedules.save(schedule);
  }

  private YoutubePublishingSchedule schedule(Long batchId, Long scheduleId) {
    YoutubePublishingSchedule schedule = schedules.findById(scheduleId).orElseThrow(() -> new YoutubePublishingException("Publishing schedule entry not found"));
    if (!schedule.getWeeklyBatch().getId().equals(batchId)) {
      throw new YoutubePublishingException("Publishing schedule entry does not belong to this batch");
    }
    return schedule;
  }

  private List<YoutubeScheduleResponse> list(Long batchId) {
    return schedules.findAllByWeeklyBatchId(batchId).stream()
        .sorted(Comparator.comparing((YoutubePublishingSchedule s) -> s.getBatchItem().getProductionDay()).thenComparing(s -> s.getBatchItem().getDailySlot()))
        .map(this::response)
        .toList();
  }

  private boolean isRetriable(int status) {
    return status == 500 || status == 502 || status == 503 || status == 504;
  }

  private HttpResponse<byte[]> send(HttpRequest request) {
    try {
      return http.send(request, HttpResponse.BodyHandlers.ofByteArray());
    } catch (InterruptedException exception) {
      Thread.currentThread().interrupt();
      throw new YoutubePublishingException("YouTube upload was interrupted", exception);
    } catch (IOException exception) {
      throw new YoutubePublishingException("YouTube request failed", exception);
    }
  }

  private void sleepBackoff(int attempts) {
    long millis = Math.min(MAX_BACKOFF.toMillis(), (1L << Math.min(attempts, 10)) * 1000L);
    try {
      TimeUnit.MILLISECONDS.sleep(millis);
    } catch (InterruptedException exception) {
      Thread.currentThread().interrupt();
      throw new YoutubePublishingException("YouTube upload was interrupted", exception);
    }
  }

  private static byte[] slice(byte[] bytes, int start, int endExclusive) {
    byte[] slice = new byte[endExclusive - start];
    System.arraycopy(bytes, start, slice, 0, slice.length);
    return slice;
  }

  private static JsonNode parse(byte[] body) {
    try {
      return new ObjectMapper().readTree(body);
    } catch (IOException exception) {
      throw new YoutubePublishingException("Unable to parse YouTube response", exception);
    }
  }

  private static Optional<Long> parseRange(String range) {
    if (range == null || range.isBlank() || !range.contains("-")) {
      return Optional.empty();
    }
    String upper = range.substring(range.indexOf('-') + 1).trim();
    try {
      return Optional.of(Long.parseLong(upper));
    } catch (NumberFormatException exception) {
      return Optional.empty();
    }
  }

  private static String safeMessage(Throwable throwable) {
    String message = throwable.getMessage();
    return message == null ? "YouTube publishing failed" : message.replaceAll("[\\r\\n]+", " ").trim();
  }

  private static String safeMessage(String message) {
    return message == null ? "YouTube publishing failed" : message.replaceAll("[\\r\\n]+", " ").trim();
  }

  private static String sanitize(byte[] body) {
    if (body == null || body.length == 0) {
      return "";
    }
    String text = new String(body, java.nio.charset.StandardCharsets.UTF_8);
    return ": " + text.replaceAll("[\\r\\n]+", " ").trim();
  }

  private static String writeJson(Map<String, Object> body) {
    try {
      return new ObjectMapper().writeValueAsString(body);
    } catch (IOException exception) {
      throw new YoutubePublishingException("Unable to serialize YouTube request", exception);
    }
  }

  private String descriptionWithHashtags(YoutubeMetadataResponse metadata) {
    String description = metadata.description();
    String hashtags = metadata.hashtags().stream().map(tag -> tag.startsWith("#") ? tag : "#" + tag).distinct().collect(Collectors.joining(" "));
    if (hashtags.isBlank() || description.toLowerCase().contains(hashtags.toLowerCase())) {
      return description;
    }
    return description + "\n\n" + hashtags;
  }

  private String scheduledWarning(JsonNode body, YoutubePublishingSchedule schedule) {
    String privacy = body.path("status").path("privacyStatus").asText(null);
    if ("private".equalsIgnoreCase(privacy) && schedule.getScheduledAt().isBefore(Instant.now())) {
      return "YouTube may require compliance verification before automated public publishing is available.";
    }
    return null;
  }

  private void requireEnabled() {
    if (!properties.publishingEnabled()) {
      throw new YoutubePublishingException("YouTube publishing is disabled until YOUTUBE_PUBLISHING_ENABLED=true");
    }
  }

  private String decrypt(String value) {
    return cipher.decrypt(value);
  }

  private static class PermanentUploadException extends RuntimeException {
    PermanentUploadException(String message) { super(message); }
    PermanentUploadException(String message, Throwable cause) { super(message, cause); }
  }

  private record UploadOutcome(String youtubeVideoId, String warning, boolean scheduled) {}
}
