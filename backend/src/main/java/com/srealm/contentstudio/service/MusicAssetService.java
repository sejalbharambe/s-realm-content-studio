package com.srealm.contentstudio.service;

import com.srealm.contentstudio.api.dto.MusicAssetResponse;
import com.srealm.contentstudio.domain.MusicAsset;
import com.srealm.contentstudio.domain.ProjectMusicSettings;
import com.srealm.contentstudio.repository.MusicAssetRepository;
import com.srealm.contentstudio.repository.ProjectMusicSettingsRepository;
import com.srealm.contentstudio.service.exception.InvalidMusicAssetException;
import com.srealm.contentstudio.service.exception.MusicAssetNotFoundException;
import com.srealm.contentstudio.service.exception.MusicAssetProcessingException;
import com.srealm.contentstudio.service.exception.VideoAssetProcessingException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

@Service
public class MusicAssetService {

  private static final Set<String> SUPPORTED_EXTENSIONS = Set.of("mp3", "wav", "m4a", "ogg");
  private static final Map<String, String> CONTENT_TYPES =
      Map.of(
          "mp3", "audio/mpeg",
          "wav", "audio/wav",
          "m4a", "audio/mp4",
          "ogg", "audio/ogg");

  private final MusicAssetRepository repository;
  private final ProjectMusicSettingsRepository settingsRepository;
  private final MusicStorageProperties storageProperties;
  private final AudioMetadataExtractor metadataExtractor;

  public MusicAssetService(
      MusicAssetRepository repository,
      ProjectMusicSettingsRepository settingsRepository,
      MusicStorageProperties storageProperties,
      AudioMetadataExtractor metadataExtractor) {
    this.repository = repository;
    this.settingsRepository = settingsRepository;
    this.storageProperties = storageProperties;
    this.metadataExtractor = metadataExtractor;
  }

  @Transactional(readOnly = true)
  public List<MusicAssetResponse> listAssets() {
    return repository.findAllByOrderByCreatedAtDesc().stream().map(MusicAssetResponse::from).toList();
  }

  @Transactional(readOnly = true)
  public MusicAssetResponse getAsset(Long id) {
    return MusicAssetResponse.from(findAsset(id));
  }

  @Transactional
  public MusicAssetResponse uploadAsset(MultipartFile file) {
    String originalFilename = validateAndGetFilename(file);
    String extension = StringUtils.getFilenameExtension(originalFilename).toLowerCase(Locale.ROOT);
    Path storedPath = ensureStorageDirectory().resolve(UUID.randomUUID() + "." + extension);
    try (InputStream inputStream = file.getInputStream()) {
      Files.copy(inputStream, storedPath, StandardCopyOption.REPLACE_EXISTING);
      AudioMetadata metadata = metadataExtractor.extract(storedPath);
      if (metadata.durationSeconds() <= 0d) {
        throw new MusicAssetProcessingException("Music duration must be greater than zero");
      }

      MusicAsset asset = new MusicAsset();
      asset.setOriginalFilename(originalFilename);
      asset.setStoredFilename(storedPath.getFileName().toString());
      asset.setStoredPath(storedPath.toAbsolutePath().toString());
      asset.setFileType(CONTENT_TYPES.get(extension));
      asset.setFormat(metadata.format());
      asset.setFileSize(Files.size(storedPath));
      asset.setDurationSeconds(metadata.durationSeconds());
      return MusicAssetResponse.from(repository.save(asset));
    } catch (VideoAssetProcessingException exception) {
      deleteQuietly(storedPath);
      throw new MusicAssetProcessingException("Unable to read the uploaded music file", exception);
    } catch (IOException exception) {
      deleteQuietly(storedPath);
      throw new MusicAssetProcessingException("Unable to store the uploaded music file", exception);
    } catch (RuntimeException exception) {
      deleteQuietly(storedPath);
      throw exception;
    }
  }

  @Transactional
  public void deleteAsset(Long id) {
    MusicAsset asset = findAsset(id);
    List<ProjectMusicSettings> settings = settingsRepository.findAllByMusicAssetId(id);
    settings.forEach(item -> item.setMusicAsset(null));
    settingsRepository.saveAll(settings);
    repository.delete(asset);
    deleteQuietly(Path.of(asset.getStoredPath()));
  }

  @Transactional(readOnly = true)
  public Path resolveStoredPath(Long id) {
    MusicAsset asset = findAsset(id);
    Path path = Path.of(asset.getStoredPath());
    if (!Files.isRegularFile(path)) {
      throw new MusicAssetProcessingException("Music file is missing: " + asset.getOriginalFilename());
    }
    return path;
  }

  @Transactional(readOnly = true)
  public MusicAsset findAsset(Long id) {
    return repository.findById(id)
        .orElseThrow(() -> new MusicAssetNotFoundException("Music asset not found: " + id));
  }

  private String validateAndGetFilename(MultipartFile file) {
    if (file == null || file.isEmpty()) {
      throw new InvalidMusicAssetException("Please choose a music file to upload");
    }
    String original = StringUtils.getFilename(file.getOriginalFilename() == null ? "" : file.getOriginalFilename());
    String extension = StringUtils.getFilenameExtension(original == null ? "" : original);
    if (original == null || original.isBlank() || extension == null
        || !SUPPORTED_EXTENSIONS.contains(extension.toLowerCase(Locale.ROOT))) {
      throw new InvalidMusicAssetException("Only MP3, WAV, M4A, and OGG music files can be uploaded");
    }
    return original;
  }

  private Path ensureStorageDirectory() {
    Path directory = storageProperties.getDirectory();
    if (directory == null) {
      throw new MusicAssetProcessingException("Music storage directory is not configured");
    }
    try {
      Files.createDirectories(directory);
      return directory;
    } catch (IOException exception) {
      throw new MusicAssetProcessingException("Unable to create the music storage directory", exception);
    }
  }

  private void deleteQuietly(Path path) {
    try { Files.deleteIfExists(path); } catch (IOException ignored) { /* Best effort cleanup. */ }
  }
}
