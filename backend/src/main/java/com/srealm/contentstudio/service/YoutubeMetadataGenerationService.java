package com.srealm.contentstudio.service;

import com.srealm.contentstudio.api.dto.YoutubeMetadataQualityResponse;
import com.srealm.contentstudio.api.dto.YoutubeMetadataResponse;
import com.srealm.contentstudio.api.dto.YoutubeMetadataUpdateRequest;
import com.srealm.contentstudio.domain.GeneratedVideo;
import com.srealm.contentstudio.domain.VideoProject;
import com.srealm.contentstudio.domain.WeeklyBatch;
import com.srealm.contentstudio.domain.WeeklyBatchItem;
import com.srealm.contentstudio.domain.WeeklyBatchItemStatus;
import com.srealm.contentstudio.domain.YoutubeMetadata;
import com.srealm.contentstudio.domain.YoutubeMetadataStatus;
import com.srealm.contentstudio.domain.YoutubePublishingSettings;
import com.srealm.contentstudio.repository.GeneratedVideoRepository;
import com.srealm.contentstudio.repository.VideoProjectRepository;
import com.srealm.contentstudio.repository.WeeklyBatchItemRepository;
import com.srealm.contentstudio.repository.WeeklyBatchRepository;
import com.srealm.contentstudio.repository.YoutubeMetadataRepository;
import com.srealm.contentstudio.service.exception.YoutubePublishingException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class YoutubeMetadataGenerationService {

  private static final List<String> FALLBACK_HASHTAGS = List.of("#ShortStory", "#StoryTime", "#Shorts");

  private final WeeklyBatchRepository batches;
  private final WeeklyBatchItemRepository items;
  private final GeneratedVideoRepository generatedVideos;
  private final VideoProjectRepository projects;
  private final YoutubeMetadataRepository metadataRepository;
  private final YoutubePublishingSettingsService settingsService;
  private final YoutubeMetadataValidationService validationService;
  private final ObjectProvider<YoutubeMetadataAiProvider> aiProvider;

  public YoutubeMetadataGenerationService(
      WeeklyBatchRepository batches,
      WeeklyBatchItemRepository items,
      GeneratedVideoRepository generatedVideos,
      VideoProjectRepository projects,
      YoutubeMetadataRepository metadataRepository,
      YoutubePublishingSettingsService settingsService,
      YoutubeMetadataValidationService validationService,
      ObjectProvider<YoutubeMetadataAiProvider> aiProvider) {
    this.batches = batches;
    this.items = items;
    this.generatedVideos = generatedVideos;
    this.projects = projects;
    this.metadataRepository = metadataRepository;
    this.settingsService = settingsService;
    this.validationService = validationService;
    this.aiProvider = aiProvider;
  }

  @Transactional(readOnly = true)
  public List<YoutubeMetadataResponse> list(Long batchId) {
    return responsesFor(batchId).stream()
        .sorted(Comparator.comparing(YoutubeMetadataResponse::batchItemId))
        .toList();
  }

  @Transactional
  public List<YoutubeMetadataResponse> generateBatch(Long batchId) {
    WeeklyBatch batch = batch(batchId);
    List<WeeklyBatchItem> batchItems = completedItems(batchId);
    for (WeeklyBatchItem item : batchItems) {
      if (metadataRepository.findByGeneratedVideoId(item.getGeneratedVideoId())
          .filter(metadata -> metadata.getStatus() == YoutubeMetadataStatus.APPROVED)
          .isPresent()) {
        continue;
      }
      try {
        generateForItem(batch, item, false);
      } catch (RuntimeException exception) {
        markNeedsReview(batch, item, exception.getMessage());
      }
    }
    return list(batchId);
  }

  @Transactional
  public YoutubeMetadataResponse regenerate(Long batchId, Long metadataId) {
    YoutubeMetadata metadata = find(batchId, metadataId);
    WeeklyBatchItem item = item(metadata.getBatchItemId(), batchId);
    return generateForItem(batch(batchId), item, true);
  }

  @Transactional
  public YoutubeMetadataResponse update(
      Long batchId, Long metadataId, YoutubeMetadataUpdateRequest request) {
    YoutubeMetadata metadata = find(batchId, metadataId);
    YoutubePublishingSettings settings = settingsService.entity();
    YoutubeMetadataDraft draft =
        new YoutubeMetadataDraft(
            clean(request.title()),
            clean(request.description()),
            request.hashtags().stream().map(YoutubeMetadataGenerationService::cleanHashTag).filter(value -> !value.isBlank()).distinct().limit(7).toList(),
            request.tags().stream().map(YoutubeMetadataGenerationService::cleanEntry).filter(value -> !value.isBlank()).distinct().limit(15).toList(),
            cleanOrDefault(request.categoryId(), settings.getDefaultCategoryId()),
            cleanOrDefault(request.language(), settings.getDefaultLanguage()),
            request.madeForKids());
    List<String> validationErrors = validationService.validate(draft);
    boolean changed = isDifferent(metadata, draft);
    applyDraft(metadata, draft);
    if (metadata.getStatus() == YoutubeMetadataStatus.APPROVED && !changed) {
      metadata.setStatus(YoutubeMetadataStatus.APPROVED);
    } else if (metadata.getStatus() == YoutubeMetadataStatus.APPROVED) {
      metadata.setStatus(YoutubeMetadataStatus.NEEDS_REVIEW);
    } else if (validationErrors.isEmpty()) {
      metadata.setStatus(YoutubeMetadataStatus.GENERATED);
    } else {
      metadata.setStatus(YoutubeMetadataStatus.NEEDS_REVIEW);
    }
    YoutubeMetadata saved = metadataRepository.save(metadata);
    return toResponse(saved, responsesFor(batchId), validationErrors);
  }

  @Transactional
  public YoutubeMetadataResponse approve(Long batchId, Long metadataId) {
    YoutubeMetadata metadata = find(batchId, metadataId);
    YoutubeMetadataDraft draft = draft(metadata);
    List<String> errors = validationService.validate(draft);
    if (!errors.isEmpty()) {
      throw new YoutubePublishingException(String.join("; ", errors));
    }
    metadata.setStatus(YoutubeMetadataStatus.APPROVED);
    return toResponse(metadataRepository.save(metadata), responsesFor(batchId), errors);
  }

  @Transactional
  public List<YoutubeMetadataResponse> approveAllReady(Long batchId) {
    for (YoutubeMetadata metadata : metadataRepository.findAllByBatchItemIdIn(batchItemIds(batchId))) {
      if (metadata.getStatus() == YoutubeMetadataStatus.APPROVED) {
        continue;
      }
      if (validationService.validate(draft(metadata)).isEmpty()) {
        metadata.setStatus(YoutubeMetadataStatus.APPROVED);
        metadataRepository.save(metadata);
      }
    }
    return list(batchId);
  }

  @Transactional(readOnly = true)
  public Optional<YoutubeMetadata> findByGeneratedVideoId(Long generatedVideoId) {
    return metadataRepository.findByGeneratedVideoId(generatedVideoId);
  }

  private YoutubeMetadataResponse generateForItem(
      WeeklyBatch batch, WeeklyBatchItem item, boolean force) {
    GeneratedVideo generatedVideo =
        generatedVideos.findById(item.getGeneratedVideoId())
            .orElseThrow(
                () ->
                    new YoutubePublishingException(
                        "Generated video is missing for batch item " + item.getId()));
    VideoProject project =
        projects.findById(item.getProject().getId())
            .orElseThrow(
                () ->
                    new YoutubePublishingException(
                        "Video project is missing for batch item " + item.getId()));
    YoutubePublishingSettings settings = settingsService.entity();
    try {
      YoutubeMetadataDraft draft = draftFromStory(batch, item, project, generatedVideo, settings, force);
      YoutubeMetadata metadata =
          metadataRepository.findByGeneratedVideoId(generatedVideo.getId()).orElseGet(YoutubeMetadata::new);
      applyDraft(metadata, draft);
      metadata.setGeneratedVideoId(generatedVideo.getId());
      metadata.setProjectId(project.getId());
      metadata.setBatchItemId(item.getId());
      metadata.setStatus(
          validationService.validate(draft).isEmpty()
              ? YoutubeMetadataStatus.GENERATED
              : YoutubeMetadataStatus.NEEDS_REVIEW);
      YoutubeMetadata saved = metadataRepository.save(metadata);
      return toResponse(saved, responsesFor(batch.getId()), List.of());
    } catch (RuntimeException exception) {
      return markNeedsReview(batch, item, exception.getMessage());
    }
  }

  private YoutubeMetadataResponse markNeedsReview(WeeklyBatch batch, WeeklyBatchItem item, String reason) {
    YoutubePublishingSettings settings = settingsService.entity();
    YoutubeMetadata metadata =
        metadataRepository.findByGeneratedVideoId(item.getGeneratedVideoId()).orElseGet(YoutubeMetadata::new);
    YoutubeMetadataDraft draft =
        new YoutubeMetadataDraft(
            titleFromStory(item.getProject().getProjectName(), item.getProject().getStoryText(), item.getSequenceOrder()),
            summaryFromStory(item.getProject().getStoryText(), item.getProject().getProjectName(), settings),
            hashtagsFromStory(item.getProject().getStoryText(), settings),
            tagsFromStory(item.getProject().getStoryText(), item.getProject().getProjectName()),
            settings.getDefaultCategoryId(),
            settings.getDefaultLanguage(),
            settings.isDefaultMadeForKids());
    applyDraft(metadata, draft);
    metadata.setGeneratedVideoId(item.getGeneratedVideoId());
    metadata.setProjectId(item.getProject().getId());
    metadata.setBatchItemId(item.getId());
    metadata.setStatus(YoutubeMetadataStatus.NEEDS_REVIEW);
    YoutubeMetadata saved = metadataRepository.save(metadata);
    List<String> validationErrors = reason == null || reason.isBlank() ? List.of("Metadata generation failed") : List.of(reason);
    return toResponse(saved, responsesFor(batch.getId()), validationErrors);
  }

  private YoutubeMetadataResponse toResponse(
      YoutubeMetadata metadata, List<YoutubeMetadataResponse> batchResponses, List<String> validationErrors) {
    YoutubeMetadataDraft draft = draft(metadata);
    YoutubeMetadataQualityResponse quality =
        validationService.quality(
            draft,
            duplicateTitle(batchResponses, metadata.getId()),
            duplicateDescription(batchResponses, metadata.getId()));
    return YoutubeMetadataResponse.from(metadata, quality, validationErrors);
  }

  private List<YoutubeMetadataResponse> responsesFor(Long batchId) {
    List<YoutubeMetadata> batchMetadata = metadataRepository.findAllByBatchItemIdIn(batchItemIds(batchId));
    Map<Long, YoutubeMetadataResponse> byId =
        batchMetadata.stream()
            .map(metadata -> YoutubeMetadataResponse.from(metadata, null, List.of()))
            .collect(Collectors.toMap(YoutubeMetadataResponse::id, Function.identity()));
    return batchMetadata.stream()
        .map(metadata -> toResponse(metadata, byId.values().stream().toList(), List.of()))
        .toList();
  }

  private boolean duplicateTitle(List<YoutubeMetadataResponse> batchResponses, Long metadataId) {
    Map<String, Long> counts =
        batchResponses.stream()
            .collect(Collectors.groupingBy(response -> normalize(response.title()), Collectors.counting()));
    String key = normalize(metadataRepository.findById(metadataId).map(YoutubeMetadata::getTitle).orElse(""));
    return counts.getOrDefault(key, 0L) > 1;
  }

  private boolean duplicateDescription(List<YoutubeMetadataResponse> batchResponses, Long metadataId) {
    Map<String, Long> counts =
        batchResponses.stream()
            .collect(Collectors.groupingBy(response -> normalize(response.description()), Collectors.counting()));
    String key = normalize(metadataRepository.findById(metadataId).map(YoutubeMetadata::getDescription).orElse(""));
    return counts.getOrDefault(key, 0L) > 1;
  }

  private List<Long> batchItemIds(Long batchId) {
    return completedItems(batchId).stream().map(WeeklyBatchItem::getId).toList();
  }

  private List<WeeklyBatchItem> completedItems(Long batchId) {
    return items.findAllByBatchIdOrderBySequenceOrderAsc(batchId).stream()
        .filter(item -> item.getStatus() == WeeklyBatchItemStatus.COMPLETED && item.getGeneratedVideoId() != null)
        .toList();
  }

  private YoutubeMetadata find(Long batchId, Long metadataId) {
    YoutubeMetadata metadata =
        metadataRepository.findById(metadataId)
            .orElseThrow(() -> new YoutubePublishingException("Metadata entry not found"));
    WeeklyBatchItem item = item(metadata.getBatchItemId(), batchId);
    if (!item.getBatch().getId().equals(batchId)) {
      throw new YoutubePublishingException("Metadata entry does not belong to this batch");
    }
    return metadata;
  }

  private WeeklyBatchItem item(Long itemId, Long batchId) {
    WeeklyBatchItem item =
        items.findById(itemId)
            .orElseThrow(() -> new YoutubePublishingException("Batch item not found"));
    if (!item.getBatch().getId().equals(batchId)) {
      throw new YoutubePublishingException("Batch item does not belong to this batch");
    }
    return item;
  }

  private WeeklyBatch batch(Long batchId) {
    return batches.findById(batchId)
        .orElseThrow(() -> new YoutubePublishingException("Weekly batch not found: " + batchId));
  }

  private YoutubeMetadataDraft draft(YoutubeMetadata metadata) {
    return new YoutubeMetadataDraft(
        metadata.getTitle(),
        metadata.getDescription(),
        YoutubeMetadataResponse.split(metadata.getHashtagsText()),
        YoutubeMetadataResponse.split(metadata.getTagsText()),
        metadata.getCategoryId(),
        metadata.getLanguage(),
        metadata.isMadeForKids());
  }

  private YoutubeMetadataDraft draftFromStory(
      WeeklyBatch batch,
      WeeklyBatchItem item,
      VideoProject project,
      GeneratedVideo generatedVideo,
      YoutubePublishingSettings settings,
      boolean force) {
    YoutubeMetadataDraft base =
        new YoutubeMetadataDraft(
            titleFromStory(project.getProjectName(), project.getStoryText(), item.getSequenceOrder()),
            summaryFromStory(project.getStoryText(), project.getProjectName(), settings),
            hashtagsFromStory(project.getStoryText(), settings),
            tagsFromStory(project.getStoryText(), project.getProjectName()),
            settings.getDefaultCategoryId(),
            settings.getDefaultLanguage(),
            settings.isDefaultMadeForKids());
    YoutubeMetadataAiProvider provider = aiProvider.getIfAvailable();
    if (provider == null) {
      return base;
    }
    try {
      YoutubeMetadataDraft aiDraft =
          provider.generate(
              new YoutubeMetadataGenerationContext(
                  generatedVideo.getId(),
                  project.getId(),
                  item.getId(),
                  batch.getName(),
                  project.getProjectName(),
                  project.getStoryText(),
                  settings.getBrandName(),
                  settings.getDescriptionFooter(),
                  settings.getDefaultCategoryId(),
                  settings.getDefaultLanguage(),
                  settings.isDefaultMadeForKids(),
                  item.getSequenceOrder()));
      return aiDraft == null ? base : normalize(aiDraft, settings);
    } catch (RuntimeException exception) {
      throw exception;
    }
  }

  private YoutubeMetadataDraft normalize(YoutubeMetadataDraft draft, YoutubePublishingSettings settings) {
    List<String> hashtags =
        draft.hashtags().stream()
            .map(YoutubeMetadataGenerationService::cleanHashTag)
            .filter(value -> !value.isBlank())
            .distinct()
            .limit(7)
            .toList();
    List<String> tags =
        draft.tags().stream()
            .map(YoutubeMetadataGenerationService::cleanEntry)
            .filter(value -> !value.isBlank())
            .distinct()
            .limit(15)
            .toList();
    return new YoutubeMetadataDraft(
        trim(draft.title(), 100),
        trim(draft.description(), 5000),
        hashtags.isEmpty() ? FALLBACK_HASHTAGS : hashtags,
        tags.isEmpty() ? defaultTags(draft.description(), draft.title()) : tags,
        cleanOrDefault(draft.categoryId(), settings.getDefaultCategoryId()),
        cleanOrDefault(draft.language(), settings.getDefaultLanguage()),
        draft.madeForKids());
  }

  private void applyDraft(YoutubeMetadata metadata, YoutubeMetadataDraft draft) {
    metadata.setTitle(draft.title());
    metadata.setDescription(draft.description());
    metadata.setHashtagsText(String.join("\n", draft.hashtags()));
    metadata.setTagsText(String.join("\n", draft.tags()));
    metadata.setCategoryId(draft.categoryId());
    metadata.setLanguage(draft.language());
    metadata.setMadeForKids(draft.madeForKids());
  }

  private boolean isDifferent(YoutubeMetadata metadata, YoutubeMetadataDraft draft) {
    return !normalize(metadata.getTitle()).equals(normalize(draft.title()))
        || !normalize(metadata.getDescription()).equals(normalize(draft.description()))
        || !YoutubeMetadataResponse.split(metadata.getHashtagsText()).equals(draft.hashtags())
        || !YoutubeMetadataResponse.split(metadata.getTagsText()).equals(draft.tags())
        || !normalize(metadata.getCategoryId()).equals(normalize(draft.categoryId()))
        || !normalize(metadata.getLanguage()).equals(normalize(draft.language()))
        || metadata.isMadeForKids() != draft.madeForKids();
  }

  private List<String> defaultTags(String description, String title) {
    List<String> tags = new ArrayList<>();
    tags.add("short story");
    tags.add("storytime");
    tags.add("short stories");
    tags.add(title.toLowerCase(Locale.ROOT));
    if (description != null && description.toLowerCase(Locale.ROOT).contains("emotional")) {
      tags.add("emotional story");
    }
    return tags.stream().distinct().limit(10).toList();
  }

  private String titleFromStory(String projectName, String storyText, int sequenceOrder) {
    List<String> keywords = keywords(storyText);
    String focus = keywords.stream().limit(3).collect(Collectors.joining(" "));
    if (focus.isBlank()) {
      focus = clean(projectName);
    }
    List<String> templates =
        List.of(
            "What Happens When %s Changes Everything",
            "The Day %s Changed Everything",
            "%s... Then Everything Shifted",
            "She Never Expected %s to Happen",
            "He Found %s at the Worst Possible Time",
            "A Quiet Moment Before %s Changed Everything");
    String template = templates.get(Math.floorMod(sequenceOrder - 1, templates.size()));
    return trim(String.format(template, focus), 100);
  }

  private String summaryFromStory(String storyText, String projectName, YoutubePublishingSettings settings) {
    String hook = firstSentence(storyText);
    if (hook.isBlank()) {
      hook = clean(projectName);
    }
    StringBuilder description = new StringBuilder();
    description.append(hook).append("\n\nWatch this short story to the end.");
    if (settings.getBrandName() != null && !settings.getBrandName().isBlank()) {
      description.append("\n\n").append(settings.getBrandName().trim());
    }
    if (settings.getDescriptionFooter() != null && !settings.getDescriptionFooter().isBlank()) {
      description.append("\n\n").append(settings.getDescriptionFooter().trim());
    }
    return trim(description.toString(), 5000);
  }

  private List<String> hashtagsFromStory(String storyText, YoutubePublishingSettings settings) {
    List<String> hashtags = new ArrayList<>(FALLBACK_HASHTAGS);
    List<String> keywords = keywords(storyText);
    if (containsAny(keywords, "emotional", "heart", "father", "mother", "family", "love")) {
      hashtags.add("#EmotionalStory");
    }
    if (containsAny(keywords, "mystery", "secret", "hidden", "unknown", "watch", "time")) {
      hashtags.add("#MysteryStory");
    }
    if (containsAny(keywords, "lesson", "kind", "help", "choice", "decision", "life")) {
      hashtags.add("#LifeLesson");
    }
    if (settings.getBrandName() != null && !settings.getBrandName().isBlank()) {
      hashtags.add("#" + settings.getBrandName().replaceAll("[^A-Za-z0-9]", ""));
    }
    return hashtags.stream().map(YoutubeMetadataGenerationService::cleanHashTag).distinct().limit(7).toList();
  }

  private List<String> tagsFromStory(String storyText, String projectName) {
    List<String> values = new ArrayList<>();
    values.add("short story");
    values.add("storytime");
    values.add("motivational story");
    values.add(clean(projectName));
    values.addAll(keywords(storyText));
    return values.stream()
        .map(YoutubeMetadataGenerationService::cleanEntry)
        .filter(value -> !value.isBlank())
        .distinct()
        .limit(15)
        .toList();
  }

  private List<String> keywords(String text) {
    if (text == null) {
      return List.of();
    }
    Set<String> stopWords =
        Set.of(
            "the",
            "and",
            "with",
            "that",
            "this",
            "then",
            "when",
            "from",
            "into",
            "their",
            "there",
            "was",
            "were",
            "had",
            "have",
            "for",
            "her",
            "his",
            "she",
            "he",
            "they",
            "them",
            "him",
            "its",
            "are",
            "but",
            "not",
            "you",
            "your",
            "our",
            "out",
            "all",
            "one",
            "every",
            "everyday",
            "night");
    List<String> result = new ArrayList<>();
    for (String token : text.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9 ]", " ").split("\\s+")) {
      if (token.length() < 4 || stopWords.contains(token)) {
        continue;
      }
      if (!result.contains(token)) {
        result.add(token);
      }
    }
    return result;
  }

  private boolean containsAny(List<String> keywords, String... terms) {
    Set<String> values = Set.of(terms);
    return keywords.stream().anyMatch(values::contains);
  }

  private String firstSentence(String storyText) {
    if (storyText == null || storyText.isBlank()) {
      return "";
    }
    String[] parts = storyText.trim().split("(?<=[.!?])\\s+");
    return parts.length == 0 ? storyText.trim() : parts[0].trim();
  }

  private static String clean(String value) {
    return value == null ? "" : value.trim().replaceAll("\\s+", " ");
  }

  private static String cleanEntry(String value) {
    return clean(value);
  }

  private static String cleanHashTag(String value) {
    String cleaned = clean(value);
    if (cleaned.isBlank()) {
      return "";
    }
    String noSymbols = cleaned.replaceAll("[^A-Za-z0-9_ ]", "");
    return noSymbols.startsWith("#") ? noSymbols : "#" + noSymbols.replace(' ', '_');
  }

  private static String cleanOrDefault(String value, String fallback) {
    return value == null || value.isBlank() ? fallback : clean(value);
  }

  private static String trim(String value, int max) {
    String cleaned = clean(value);
    return cleaned.length() <= max ? cleaned : cleaned.substring(0, max).trim();
  }

  private static String normalize(String value) {
    return value == null ? "" : value.trim().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
  }
}
