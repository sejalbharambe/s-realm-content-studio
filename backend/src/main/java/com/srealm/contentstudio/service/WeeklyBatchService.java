package com.srealm.contentstudio.service;

import com.srealm.contentstudio.api.dto.CreateWeeklyBatchRequest;
import com.srealm.contentstudio.api.dto.WeeklyBatchItemResponse;
import com.srealm.contentstudio.api.dto.WeeklyBatchReorderRequest;
import com.srealm.contentstudio.api.dto.WeeklyBatchResponse;
import com.srealm.contentstudio.api.dto.WeeklyBatchStoryRequest;
import com.srealm.contentstudio.domain.ProjectAudioSettings;
import com.srealm.contentstudio.domain.ProjectStatus;
import com.srealm.contentstudio.domain.SubtitleDisplayMode;
import com.srealm.contentstudio.domain.SubtitlePosition;
import com.srealm.contentstudio.domain.SubtitleStyleSettings;
import com.srealm.contentstudio.domain.TransitionType;
import com.srealm.contentstudio.domain.VideoProject;
import com.srealm.contentstudio.domain.WeeklyBatch;
import com.srealm.contentstudio.domain.WeeklyBatchItem;
import com.srealm.contentstudio.domain.WeeklyBatchItemStatus;
import com.srealm.contentstudio.domain.WeeklyBatchStatus;
import com.srealm.contentstudio.repository.VideoProjectRepository;
import com.srealm.contentstudio.repository.WeeklyBatchItemRepository;
import com.srealm.contentstudio.repository.WeeklyBatchRepository;
import com.srealm.contentstudio.service.exception.WeeklyBatchException;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class WeeklyBatchService {
  public static final int MAX_PROJECTS = 21;
  private final WeeklyBatchRepository batches;
  private final WeeklyBatchItemRepository items;
  private final VideoProjectRepository projects;
  private final TtsVoiceCatalogService voices;
  private final SubtitleFontCatalogService fonts;

  public WeeklyBatchService(
      WeeklyBatchRepository batches,
      WeeklyBatchItemRepository items,
      VideoProjectRepository projects,
      TtsVoiceCatalogService voices,
      SubtitleFontCatalogService fonts) {
    this.batches = batches;
    this.items = items;
    this.projects = projects;
    this.voices = voices;
    this.fonts = fonts;
  }

  @Transactional
  public WeeklyBatchResponse create(CreateWeeklyBatchRequest request) {
    if (request.stories() == null || request.stories().isEmpty()) {
      throw new WeeklyBatchException("At least one story is required");
    }
    if (request.stories().size() > MAX_PROJECTS) {
      throw new WeeklyBatchException("A weekly batch cannot contain more than 21 stories");
    }
    voices.resolveProvider(request.defaultVoice());
    for (WeeklyBatchStoryRequest story : request.stories()) {
      if (story.voiceOverride() != null && !story.voiceOverride().isBlank()) {
        voices.resolveProvider(story.voiceOverride());
      }
    }
    String font = valueOr(request.subtitleFontFamily(), SubtitleStyleSettings.DEFAULT_FONT);
    if (!fonts.isAllowed(font)) {
      throw new WeeklyBatchException("Unsupported subtitle font: " + font);
    }
    double transitionDuration = valueOr(request.transitionDurationSeconds(), 0.4d);
    if (transitionDuration < 0.2d || transitionDuration > 1.5d) {
      throw new WeeklyBatchException("Transition duration must be between 0.2 and 1.5 seconds");
    }

    WeeklyBatch batch = new WeeklyBatch();
    batch.setName(request.name().trim());
    batch.setWeekStartDate(request.weekStartDate());
    batch.setStatus(WeeklyBatchStatus.READY);
    batch.setTotalProjects(request.stories().size());
    batch.setDefaultVoice(request.defaultVoice());
    batch.setSubtitleDisplayMode(valueOr(request.subtitleDisplayMode(), SubtitleDisplayMode.SENTENCE));
    batch.setSubtitleFontFamily(font);
    batch.setSubtitleFontSize(valueOr(request.subtitleFontSize(), 48));
    batch.setSubtitleTextColor(valueOr(request.subtitleTextColor(), "#FFFFFF").toUpperCase());
    batch.setSubtitleOutlineColor(valueOr(request.subtitleOutlineColor(), "#000000").toUpperCase());
    batch.setSubtitleOutlineWidth(valueOr(request.subtitleOutlineWidth(), 2d));
    batch.setSubtitlePosition(valueOr(request.subtitlePosition(), SubtitlePosition.BOTTOM));
    batch.setSubtitleBold(Boolean.TRUE.equals(request.subtitleBold()));
    batch.setSubtitleBackgroundEnabled(Boolean.TRUE.equals(request.subtitleBackgroundEnabled()));
    batch.setSubtitleBackgroundColor(valueOr(request.subtitleBackgroundColor(), "#000000").toUpperCase());
    batch.setSubtitleBackgroundOpacity(valueOr(request.subtitleBackgroundOpacity(), 65));
    batch.setTransitionType(valueOr(request.transitionType(), TransitionType.CROSSFADE));
    batch.setTransitionDurationSeconds(transitionDuration);
    batch.setNarrationVolumePercent(valueOr(request.narrationVolumePercent(), 100));
    batch.setOriginalAudioVolumePercent(valueOr(request.originalAudioVolumePercent(), 15));
    batch.setMuteOriginalAudio(Boolean.TRUE.equals(request.muteOriginalAudio()));
    batch = batches.save(batch);

    for (int index = 0; index < request.stories().size(); index++) {
      WeeklyBatchStoryRequest story = request.stories().get(index);
      VideoProject project = createProject(batch, story, index);
      WeeklyBatchItem item = new WeeklyBatchItem();
      item.setBatch(batch);
      item.setProject(project);
      assignSlot(item, index);
      String override = blankToNull(story.voiceOverride());
      item.setVoiceOverride(override);
      item.setSelectedVoice(override == null ? batch.getDefaultVoice() : override);
      item.setStatus(WeeklyBatchItemStatus.QUEUED);
      items.save(item);
    }
    return get(batch.getId());
  }

  private VideoProject createProject(WeeklyBatch batch, WeeklyBatchStoryRequest story, int index) {
    VideoProject project = new VideoProject();
    project.setProjectName(batch.getName() + " - Video " + (index + 1));
    project.setStoryText(story.text().trim());
    project.setStatus(ProjectStatus.VOICE_PENDING);
    project.setTransitionType(batch.getTransitionType());
    project.setTransitionDurationSeconds(batch.getTransitionDurationSeconds());

    ProjectAudioSettings audio = new ProjectAudioSettings();
    audio.setProject(project);
    audio.setNarrationVolumePercent(batch.getNarrationVolumePercent());
    audio.setOriginalVideoAudioVolumePercent(batch.getOriginalAudioVolumePercent());
    audio.setMuteOriginalVideoAudio(batch.isMuteOriginalAudio());
    project.setAudioSettings(audio);

    SubtitleStyleSettings style = new SubtitleStyleSettings();
    style.setProject(project);
    style.setDisplayMode(batch.getSubtitleDisplayMode());
    style.setFontFamily(batch.getSubtitleFontFamily());
    style.setFontSize(batch.getSubtitleFontSize());
    style.setTextColor(batch.getSubtitleTextColor());
    style.setOutlineColor(batch.getSubtitleOutlineColor());
    style.setOutlineWidth(batch.getSubtitleOutlineWidth());
    style.setPosition(batch.getSubtitlePosition());
    style.setBold(batch.isSubtitleBold());
    style.setBackgroundEnabled(batch.isSubtitleBackgroundEnabled());
    style.setBackgroundColor(batch.getSubtitleBackgroundColor());
    style.setBackgroundOpacity(batch.getSubtitleBackgroundOpacity());
    project.setSubtitleStyleSettings(style);
    return projects.save(project);
  }

  @Transactional(readOnly = true)
  public WeeklyBatchResponse get(Long id) {
    WeeklyBatch batch = find(id);
    List<WeeklyBatchItemResponse> responses = items.findAllByBatchIdOrderBySequenceOrderAsc(id)
        .stream().map(WeeklyBatchItemResponse::from).toList();
    return WeeklyBatchResponse.from(batch, responses);
  }

  @Transactional(readOnly = true)
  public List<WeeklyBatchResponse> list() {
    return batches.findAllByOrderByWeekStartDateDescCreatedAtDesc().stream()
        .map(batch -> get(batch.getId())).toList();
  }

  @Transactional
  public WeeklyBatchResponse reorder(Long id, WeeklyBatchReorderRequest request) {
    WeeklyBatch batch = find(id);
    if (batch.getStatus() != WeeklyBatchStatus.READY && batch.getStatus() != WeeklyBatchStatus.DRAFT) {
      throw new WeeklyBatchException("Only an unstarted batch can be reordered");
    }
    List<WeeklyBatchItem> existing = items.findAllByBatchIdOrderBySequenceOrderAsc(id);
    Set<Long> expected = existing.stream().map(WeeklyBatchItem::getId).collect(java.util.stream.Collectors.toSet());
    if (request.itemIds().size() != existing.size()
        || !expected.equals(new HashSet<>(request.itemIds()))) {
      throw new WeeklyBatchException("Reorder must contain every batch item exactly once");
    }
    for (int index = 0; index < request.itemIds().size(); index++) {
      Long itemId = request.itemIds().get(index);
      WeeklyBatchItem item = existing.stream().filter(value -> value.getId().equals(itemId)).findFirst().orElseThrow();
      assignSlot(item, index);
      item.getProject().setProjectName(batch.getName() + " - Video " + (index + 1));
      items.save(item);
      projects.save(item.getProject());
    }
    return get(id);
  }

  @Transactional
  public WeeklyBatchResponse queueForStart(Long id) {
    WeeklyBatch batch = find(id);
    if (batch.getStatus() == WeeklyBatchStatus.PROCESSING) {
      throw new WeeklyBatchException("The weekly batch is already processing");
    }
    boolean queued = items.findAllByBatchIdOrderBySequenceOrderAsc(id).stream()
        .anyMatch(item -> item.getStatus() == WeeklyBatchItemStatus.QUEUED);
    if (!queued) throw new WeeklyBatchException("The weekly batch has no queued projects");
    batch.setCancelRequested(false);
    batch.setStatus(WeeklyBatchStatus.PROCESSING);
    if (batch.getStartedAt() == null) batch.setStartedAt(Instant.now());
    batches.save(batch);
    return get(id);
  }

  @Transactional
  public WeeklyBatchResponse retryOne(Long batchId, Long itemId) {
    WeeklyBatch batch = find(batchId);
    if (batch.getStatus() == WeeklyBatchStatus.PROCESSING) {
      throw new WeeklyBatchException("Wait for current processing to finish before retrying");
    }
    WeeklyBatchItem item = items.findById(itemId).orElseThrow(() -> new WeeklyBatchException("Batch item not found"));
    if (!item.getBatch().getId().equals(batchId) || item.getStatus() != WeeklyBatchItemStatus.FAILED) {
      throw new WeeklyBatchException("Only a failed item in this batch can be retried");
    }
    item.setStatus(WeeklyBatchItemStatus.QUEUED); item.setFailureReason(null); items.save(item);
    batch.setStatus(WeeklyBatchStatus.PROCESSING); batch.setCancelRequested(false); batches.save(batch);
    return get(batchId);
  }

  @Transactional
  public WeeklyBatchResponse retryFailed(Long id) {
    WeeklyBatch batch = find(id);
    if (batch.getStatus() == WeeklyBatchStatus.PROCESSING) {
      throw new WeeklyBatchException("Wait for current processing to finish before retrying");
    }
    List<WeeklyBatchItem> failed = items.findAllByBatchIdAndStatus(id, WeeklyBatchItemStatus.FAILED);
    if (failed.isEmpty()) throw new WeeklyBatchException("The weekly batch has no failed projects");
    failed.forEach(item -> { item.setStatus(WeeklyBatchItemStatus.QUEUED); item.setFailureReason(null); });
    items.saveAll(failed); batch.setStatus(WeeklyBatchStatus.PROCESSING); batch.setCancelRequested(false); batches.save(batch);
    return get(id);
  }

  @Transactional
  public WeeklyBatchResponse cancel(Long id) {
    WeeklyBatch batch = find(id); batch.setCancelRequested(true);
    List<WeeklyBatchItem> queued = items.findAllByBatchIdAndStatus(id, WeeklyBatchItemStatus.QUEUED);
    queued.forEach(item -> item.setStatus(WeeklyBatchItemStatus.CANCELLED)); items.saveAll(queued);
    batches.save(batch); recalculate(id); return get(id);
  }

  @Transactional
  public void recalculate(Long id) {
    WeeklyBatch batch = find(id);
    long completed = items.countByBatchIdAndStatus(id, WeeklyBatchItemStatus.COMPLETED);
    long failed = items.countByBatchIdAndStatus(id, WeeklyBatchItemStatus.FAILED);
    long cancelled = items.countByBatchIdAndStatus(id, WeeklyBatchItemStatus.CANCELLED);
    long queued = items.countByBatchIdAndStatus(id, WeeklyBatchItemStatus.QUEUED);
    long active = batch.getTotalProjects() - completed - failed - cancelled - queued;
    batch.setCompletedProjects((int) completed); batch.setFailedProjects((int) failed); batch.setCancelledProjects((int) cancelled);
    if (active == 0 && queued == 0) {
      batch.setCompletedAt(Instant.now());
      if (cancelled > 0 && completed == 0 && failed == 0) batch.setStatus(WeeklyBatchStatus.CANCELLED);
      else if (failed > 0 || cancelled > 0) batch.setStatus(completed > 0 ? WeeklyBatchStatus.PARTIAL : WeeklyBatchStatus.FAILED);
      else batch.setStatus(WeeklyBatchStatus.COMPLETED);
    }
    batches.save(batch);
  }

  private WeeklyBatch find(Long id) { return batches.findById(id).orElseThrow(() -> new WeeklyBatchException("Weekly batch not found: " + id)); }
  private void assignSlot(WeeklyBatchItem item, int index) { item.setSequenceOrder(index + 1); item.setProductionDay(index / 3 + 1); item.setDailySlot(index % 3 + 1); }
  private static String blankToNull(String value) { return value == null || value.isBlank() ? null : value; }
  private static String valueOr(String value, String fallback) { return value == null || value.isBlank() ? fallback : value; }
  private static int valueOr(Integer value, int fallback) { return value == null ? fallback : value; }
  private static double valueOr(Double value, double fallback) { return value == null ? fallback : value; }
  private static <T> T valueOr(T value, T fallback) { return value == null ? fallback : value; }
}
