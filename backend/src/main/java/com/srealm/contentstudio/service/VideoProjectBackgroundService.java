package com.srealm.contentstudio.service;

import com.srealm.contentstudio.api.dto.ProjectBackgroundsResponse;
import com.srealm.contentstudio.api.dto.UpdateProjectBackgroundsRequest;
import com.srealm.contentstudio.api.dto.VideoProjectBackgroundResponse;
import com.srealm.contentstudio.domain.NarrationAudio;
import com.srealm.contentstudio.domain.ProjectStatus;
import com.srealm.contentstudio.domain.VideoAsset;
import com.srealm.contentstudio.domain.VideoProject;
import com.srealm.contentstudio.domain.VideoProjectBackground;
import com.srealm.contentstudio.repository.NarrationAudioRepository;
import com.srealm.contentstudio.repository.VideoAssetRepository;
import com.srealm.contentstudio.repository.VideoProjectBackgroundRepository;
import com.srealm.contentstudio.repository.VideoProjectRepository;
import com.srealm.contentstudio.service.exception.VideoProjectBackgroundNotFoundException;
import com.srealm.contentstudio.service.exception.VideoProjectNotFoundException;
import com.srealm.contentstudio.service.exception.VideoAssetNotFoundException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class VideoProjectBackgroundService {

  private final VideoProjectRepository projectRepository;
  private final NarrationAudioRepository narrationAudioRepository;
  private final VideoAssetRepository videoAssetRepository;
  private final VideoProjectBackgroundRepository backgroundRepository;

  public VideoProjectBackgroundService(
      VideoProjectRepository projectRepository,
      NarrationAudioRepository narrationAudioRepository,
      VideoAssetRepository videoAssetRepository,
      VideoProjectBackgroundRepository backgroundRepository) {
    this.projectRepository = projectRepository;
    this.narrationAudioRepository = narrationAudioRepository;
    this.videoAssetRepository = videoAssetRepository;
    this.backgroundRepository = backgroundRepository;
  }

  @Transactional(readOnly = true)
  public ProjectBackgroundsResponse getBackgrounds(Long projectId) {
    VideoProject project = findProject(projectId);
    List<VideoProjectBackgroundResponse> backgrounds =
        backgroundRepository.findAllByProjectIdOrderBySequenceOrderAsc(projectId).stream()
            .map(VideoProjectBackgroundResponse::from)
            .toList();

    double narrationDuration = resolveNarrationDuration(projectId).orElse(0d);
    double totalDuration = backgrounds.stream().mapToDouble(VideoProjectBackgroundResponse::durationSeconds).sum();
    double targetDuration =
        narrationDuration > 0d ? narrationDuration : totalDuration;
    double usableDuration = Math.min(totalDuration, targetDuration);

    return new ProjectBackgroundsResponse(
        projectId, narrationDuration, targetDuration, totalDuration, usableDuration, backgrounds);
  }

  @Transactional
  public ProjectBackgroundsResponse autoSelectBackgrounds(Long projectId) {
    VideoProject project = findProject(projectId);
    List<VideoProjectBackground> existingBackgrounds =
        backgroundRepository.findAllByProjectIdOrderBySequenceOrderAsc(projectId);
    Set<Long> existingAssetIds = new HashSet<>();
    for (VideoProjectBackground background : existingBackgrounds) {
      existingAssetIds.add(background.getVideoAsset().getId());
    }

    List<VideoAsset> availableAssets = orderAvailableAssets(videoAssetRepository.findAll(), existingAssetIds);
    double targetDuration = resolveTargetDuration(project, availableAssets);
    List<BackgroundDraft> drafts = buildDrafts(availableAssets, targetDuration);
    return replaceBackgrounds(project, drafts);
  }

  @Transactional
  public ProjectBackgroundsResponse updateBackgrounds(
      Long projectId, UpdateProjectBackgroundsRequest request) {
    VideoProject project = findProject(projectId);
    List<Long> requestedAssetIds =
        request == null || request.videoAssetIds() == null ? List.of() : request.videoAssetIds();
    List<VideoAsset> selectedAssets = new ArrayList<>(requestedAssetIds.size());
    for (Long assetId : requestedAssetIds) {
      selectedAssets.add(findAsset(assetId));
    }

    double targetDuration = resolveTargetDuration(project, selectedAssets);
    List<BackgroundDraft> drafts = normalizeSelection(selectedAssets, targetDuration);
    return replaceBackgrounds(project, drafts);
  }

  @Transactional
  public void deleteBackground(Long projectId, Long backgroundId) {
    VideoProject project = findProject(projectId);
    VideoProjectBackground background =
        backgroundRepository
            .findByIdAndProjectId(backgroundId, projectId)
            .orElseThrow(
                () ->
                    new VideoProjectBackgroundNotFoundException(
                        "Background selection not found: " + backgroundId));

    backgroundRepository.delete(background);
    resequence(projectId);
    updateProjectStatus(project);
  }

  @Transactional
  public void deleteAllBackgrounds(Long projectId) {
    backgroundRepository.deleteAllByProjectId(projectId);
  }

  private ProjectBackgroundsResponse replaceBackgrounds(VideoProject project, List<BackgroundDraft> drafts) {
    backgroundRepository.deleteAllByProjectId(project.getId());

    List<VideoProjectBackground> saved = new ArrayList<>(drafts.size());
    for (int index = 0; index < drafts.size(); index++) {
      BackgroundDraft draft = drafts.get(index);
      VideoProjectBackground background = new VideoProjectBackground();
      background.setProject(project);
      background.setVideoAsset(draft.asset());
      background.setSequenceOrder(index + 1);
      background.setStartOffsetSeconds(draft.startOffsetSeconds());
      background.setDurationSeconds(draft.durationSeconds());
      saved.add(background);
    }

    if (!saved.isEmpty()) {
      backgroundRepository.saveAll(saved);
    }

    updateProjectStatus(project);
    return buildResponse(project.getId(), project);
  }

  private void updateProjectStatus(VideoProject project) {
    boolean hasBackgrounds = backgroundRepository.countByProjectId(project.getId()) > 0;
    project.setStatus(hasBackgrounds ? ProjectStatus.VIDEO_READY : ProjectStatus.VOICE_READY);
    projectRepository.save(project);
  }

  private ProjectBackgroundsResponse buildResponse(Long projectId, VideoProject project) {
    List<VideoProjectBackgroundResponse> backgrounds =
        backgroundRepository.findAllByProjectIdOrderBySequenceOrderAsc(projectId).stream()
            .map(VideoProjectBackgroundResponse::from)
            .toList();
    double narrationDuration = resolveNarrationDuration(project.getId()).orElse(0d);
    double totalDuration = backgrounds.stream().mapToDouble(VideoProjectBackgroundResponse::durationSeconds).sum();
    double targetDuration =
        narrationDuration > 0d ? narrationDuration : totalDuration;
    double usableDuration = Math.min(totalDuration, targetDuration);

    return new ProjectBackgroundsResponse(
        projectId, narrationDuration, targetDuration, totalDuration, usableDuration, backgrounds);
  }

  private void resequence(Long projectId) {
    List<VideoProjectBackground> backgrounds =
        backgroundRepository.findAllByProjectIdOrderBySequenceOrderAsc(projectId);
    for (int index = 0; index < backgrounds.size(); index++) {
      VideoProjectBackground background = backgrounds.get(index);
      background.setSequenceOrder(index + 1);
    }
    backgroundRepository.saveAll(backgrounds);
  }

  private List<BackgroundDraft> buildDrafts(List<VideoAsset> orderedAssets, double targetDuration) {
    if (orderedAssets.isEmpty() || targetDuration <= 0d) {
      return List.of();
    }

    List<BackgroundDraft> drafts = new ArrayList<>();
    double remaining = targetDuration;

    while (remaining > 0d) {
      boolean madeProgress = false;
      for (VideoAsset asset : orderedAssets) {
        if (remaining <= 0d) {
          break;
        }

        double sourceDuration = resolveAssetDuration(asset);
        if (sourceDuration <= 0d) {
          continue;
        }

        drafts.add(new BackgroundDraft(asset, 0d, sourceDuration));
        remaining -= sourceDuration;
        madeProgress = true;
      }

      if (!madeProgress) {
        break;
      }
    }

    return drafts;
  }

  private List<BackgroundDraft> normalizeSelection(List<VideoAsset> selectedAssets, double targetDuration) {
    if (selectedAssets.isEmpty()) {
      return List.of();
    }

    List<BackgroundDraft> drafts = new ArrayList<>(selectedAssets.size());
    double remaining = targetDuration > 0d ? targetDuration : selectedAssets.stream().mapToDouble(this::resolveAssetDuration).sum();

    for (VideoAsset asset : selectedAssets) {
      double sourceDuration = resolveAssetDuration(asset);
      drafts.add(new BackgroundDraft(asset, 0d, sourceDuration));
      if (targetDuration > 0d) {
        remaining -= sourceDuration;
      }
    }

    return drafts;
  }

  private List<VideoAsset> orderAvailableAssets(List<VideoAsset> assets, Set<Long> preferredAssetIds) {
    Comparator<VideoAsset> comparator =
        Comparator.comparing(
                (VideoAsset asset) -> asset.getOriginalFilename().toLowerCase(Locale.ROOT))
            .thenComparing(VideoAsset::getId);

    List<VideoAsset> ordered = new ArrayList<>(assets);
    ordered.sort(comparator);

    List<VideoAsset> notPreferred = new ArrayList<>();
    List<VideoAsset> preferred = new ArrayList<>();
    for (VideoAsset asset : ordered) {
      if (preferredAssetIds.contains(asset.getId())) {
        preferred.add(asset);
      } else {
        notPreferred.add(asset);
      }
    }

    notPreferred.addAll(preferred);
    return notPreferred;
  }

  private double resolveAssetDuration(VideoAsset asset) {
    return Optional.ofNullable(asset.getDurationSeconds()).filter(duration -> duration > 0d).orElse(1d);
  }

  private double resolveTargetDuration(VideoProject project, List<VideoAsset> assets) {
    return resolveNarrationDuration(project.getId())
        .orElseGet(
            () ->
                assets.stream()
                    .mapToDouble(this::resolveAssetDuration)
                    .sum());
  }

  private Optional<Double> resolveNarrationDuration(Long projectId) {
    NarrationAudio narrationAudio = narrationAudioRepository.findByProjectId(projectId).orElse(null);
    if (narrationAudio == null || narrationAudio.getDurationSeconds() == null) {
      return Optional.empty();
    }

    double duration = narrationAudio.getDurationSeconds();
    if (duration <= 0d) {
      return Optional.empty();
    }

    return Optional.of(duration);
  }

  private VideoProject findProject(Long projectId) {
    return projectRepository
        .findById(projectId)
        .orElseThrow(() -> new VideoProjectNotFoundException("Video project not found: " + projectId));
  }

  private VideoAsset findAsset(Long assetId) {
    return videoAssetRepository
        .findById(assetId)
        .orElseThrow(() -> new VideoAssetNotFoundException("Video asset not found: " + assetId));
  }

  private record BackgroundDraft(VideoAsset asset, Double startOffsetSeconds, Double durationSeconds) {}
}
