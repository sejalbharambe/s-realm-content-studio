package com.srealm.contentstudio.service;

import com.srealm.contentstudio.api.dto.NarrationAudioResponse;
import com.srealm.contentstudio.api.dto.VoiceGenerationResponse;
import com.srealm.contentstudio.domain.NarrationAudio;
import com.srealm.contentstudio.domain.ProjectStatus;
import com.srealm.contentstudio.domain.VideoProject;
import com.srealm.contentstudio.repository.NarrationAudioRepository;
import com.srealm.contentstudio.repository.VideoProjectRepository;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class VoiceGenerationService {

  private final VideoProjectService projectService;
  private final VideoProjectRepository projectRepository;
  private final NarrationAudioRepository narrationAudioRepository;
  private final AudioMetadataExtractor audioMetadataExtractor;
  private final NarrationStorageProperties narrationStorageProperties;
  private final TextToSpeechService textToSpeechService;

  public VoiceGenerationService(
      VideoProjectService projectService,
      VideoProjectRepository projectRepository,
      NarrationAudioRepository narrationAudioRepository,
      AudioMetadataExtractor audioMetadataExtractor,
      NarrationStorageProperties narrationStorageProperties,
      TextToSpeechService textToSpeechService) {
    this.projectService = projectService;
    this.projectRepository = projectRepository;
    this.narrationAudioRepository = narrationAudioRepository;
    this.audioMetadataExtractor = audioMetadataExtractor;
    this.narrationStorageProperties = narrationStorageProperties;
    this.textToSpeechService = textToSpeechService;
  }

  @Transactional
  public VoiceGenerationResponse generateVoice(Long projectId, String selectedVoice) {
    VideoProject project = projectService.findProject(projectId);
    TextToSpeechGenerationResult result = textToSpeechService.generateNarration(project, selectedVoice);

    Path audioPath = result.audioPath();
    if (audioPath == null) {
      throw new IllegalStateException("Text-to-speech did not return an audio file");
    }

    ensureNarrationDirectory();
    AudioMetadata metadata = audioMetadataExtractor.extract(audioPath);
    Path finalPath = createNarrationPath(projectId, audioPath.getFileName().toString());
    String previousPath = null;
    if (narrationAudioRepository.findByProjectId(projectId).isPresent()) {
      previousPath = narrationAudioRepository.findByProjectId(projectId).map(NarrationAudio::getFilePath).orElse(null);
    }
    moveAudioIfNeeded(audioPath, finalPath);

    NarrationAudio narrationAudio =
        narrationAudioRepository
            .findByProjectId(projectId)
            .map(
                existing -> {
                  existing.setProject(project);
                  existing.setFilePath(finalPath.toAbsolutePath().toString());
                  existing.setDurationSeconds(metadata.durationSeconds());
                  existing.setFormat(metadata.format());
                  existing.setSelectedVoice(result.selectedVoice());
                  return existing;
                })
            .orElseGet(
                () -> {
                  NarrationAudio created = new NarrationAudio();
                  created.setProject(project);
                  created.setFilePath(finalPath.toAbsolutePath().toString());
                  created.setDurationSeconds(metadata.durationSeconds());
                  created.setFormat(metadata.format());
                  created.setSelectedVoice(result.selectedVoice());
                  return created;
                });

    try {
      narrationAudio = narrationAudioRepository.save(narrationAudio);
      project.setNarrationAudio(narrationAudio);
      project.setStatus(ProjectStatus.VOICE_READY);
      projectRepository.save(project);
      if (previousPath != null && !previousPath.equals(narrationAudio.getFilePath())) {
        deleteFileQuietly(previousPath);
      }
      return new VoiceGenerationResponse(
          VoiceGenerationState.READY.name(),
          "Voice generated successfully",
          narrationAudio.getSelectedVoice(),
          NarrationAudioResponse.from(narrationAudio));
    } catch (RuntimeException exception) {
      deleteFileQuietly(finalPath.toString());
      throw exception;
    }
  }

  @Transactional(readOnly = true)
  public Optional<NarrationAudioResponse> getNarrationResponse(Long projectId) {
    return narrationAudioRepository.findByProjectId(projectId).map(NarrationAudioResponse::from);
  }

  @Transactional(readOnly = true)
  public Optional<Path> getNarrationFile(Long projectId) {
    return narrationAudioRepository.findByProjectId(projectId).map(audio -> Path.of(audio.getFilePath()));
  }

  private void ensureNarrationDirectory() {
    Path directory = narrationStorageProperties.getDirectory();
    if (directory == null) {
      return;
    }
    try {
      Files.createDirectories(directory);
    } catch (Exception ignored) {
      // Best effort for the development workflow.
    }
  }

  private Path createNarrationPath(Long projectId, String sourceFileName) {
    Path directory = narrationStorageProperties.getDirectory();
    if (directory == null) {
      directory = Path.of(System.getProperty("java.io.tmpdir"), "s-realm-content-studio", "narrations");
    }
    String extension = "";
    int dotIndex = sourceFileName == null ? -1 : sourceFileName.lastIndexOf('.');
    if (dotIndex >= 0) {
      extension = sourceFileName.substring(dotIndex);
    }
    String fileName =
        "project-" + projectId + "-narration-" + UUID.randomUUID().toString().replace('-', '_') + extension;
    return directory.resolve(fileName);
  }

  private void moveAudioIfNeeded(Path sourcePath, Path destinationPath) {
    try {
      Files.createDirectories(destinationPath.getParent());
      if (!sourcePath.toAbsolutePath().equals(destinationPath.toAbsolutePath())) {
        Files.move(sourcePath, destinationPath);
      }
    } catch (Exception exception) {
      throw new IllegalStateException("Unable to persist narration audio file", exception);
    }
  }

  private void deleteFileQuietly(String filePath) {
    try {
      if (filePath != null && !filePath.isBlank()) {
        Files.deleteIfExists(Path.of(filePath));
      }
    } catch (Exception ignored) {
      // Best effort cleanup.
    }
  }
}
