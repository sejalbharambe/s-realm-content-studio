package com.srealm.contentstudio.service;

import com.srealm.contentstudio.api.dto.VideoAssetResponse;
import com.srealm.contentstudio.domain.VideoAsset;
import com.srealm.contentstudio.repository.VideoAssetRepository;
import com.srealm.contentstudio.service.exception.InvalidVideoAssetException;
import com.srealm.contentstudio.service.exception.VideoAssetNotFoundException;
import com.srealm.contentstudio.service.exception.VideoAssetProcessingException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.transaction.annotation.Transactional;

@Service
public class VideoAssetService {

  private static final Set<String> SUPPORTED_EXTENSIONS =
      Set.of("mp4", "mov", "m4v", "avi", "mkv", "webm", "mpeg", "mpg", "ts", "3gp");

  private final VideoAssetRepository repository;
  private final AssetStorageProperties storageProperties;
  private final VideoMetadataExtractor metadataExtractor;

  public VideoAssetService(
      VideoAssetRepository repository,
      AssetStorageProperties storageProperties,
      VideoMetadataExtractor metadataExtractor) {
    this.repository = repository;
    this.storageProperties = storageProperties;
    this.metadataExtractor = metadataExtractor;
  }

  @Transactional(readOnly = true)
  public List<VideoAssetResponse> listAssets() {
    return repository.findAllByOrderByCreatedAtDesc().stream().map(VideoAssetResponse::from).toList();
  }

  @Transactional(readOnly = true)
  public VideoAssetResponse getAsset(Long id) {
    return VideoAssetResponse.from(findAsset(id));
  }

  @Transactional
  public VideoAssetResponse uploadAsset(MultipartFile file) {
    validateFile(file);
    Path storageDirectory = ensureStorageDirectory();
    String originalFilename = extractOriginalFilename(file);
    String extension = determineExtension(originalFilename, file.getContentType());
    String storedFilename = UUID.randomUUID() + "." + extension;
    Path storedPath = storageDirectory.resolve(storedFilename);

    try (InputStream inputStream = file.getInputStream()) {
      Files.copy(inputStream, storedPath, StandardCopyOption.REPLACE_EXISTING);
      VideoMetadata metadata = metadataExtractor.extract(storedPath);

      VideoAsset asset = new VideoAsset();
      asset.setOriginalFilename(originalFilename);
      asset.setStoredFilename(storedFilename);
      asset.setStoredPath(storedPath.toAbsolutePath().toString());
      asset.setFileType(file.getContentType() != null ? file.getContentType() : "video/" + extension);
      asset.setFileSize(file.getSize());
      asset.setDurationSeconds(metadata.durationSeconds());
      asset.setWidth(metadata.width());
      asset.setHeight(metadata.height());

      return VideoAssetResponse.from(repository.save(asset));
    } catch (IOException exception) {
      deleteQuietly(storedPath);
      throw new VideoAssetProcessingException("Unable to store the uploaded video", exception);
    } catch (RuntimeException exception) {
      deleteQuietly(storedPath);
      throw exception;
    }
  }

  @Transactional
  public void deleteAsset(Long id) {
    VideoAsset asset = findAsset(id);
    deleteQuietly(Path.of(asset.getStoredPath()));
    repository.delete(asset);
  }

  @Transactional(readOnly = true)
  public Path resolveStoredPath(Long id) {
    return Path.of(findAsset(id).getStoredPath());
  }

  @Transactional(readOnly = true)
  public VideoAsset findAsset(Long id) {
    return repository
        .findById(id)
        .orElseThrow(() -> new VideoAssetNotFoundException("Video asset not found: " + id));
  }

  private void validateFile(MultipartFile file) {
    if (file == null || file.isEmpty()) {
      throw new InvalidVideoAssetException("Please choose a video file to upload");
    }
    String originalFilename = extractOriginalFilename(file);
    String extension = StringUtils.getFilenameExtension(originalFilename);
    String contentType = file.getContentType();
    boolean supportedByExtension = extension != null && SUPPORTED_EXTENSIONS.contains(extension.toLowerCase(Locale.ROOT));
    boolean supportedByContentType = contentType != null && contentType.toLowerCase(Locale.ROOT).startsWith("video/");

    if (!supportedByExtension && !supportedByContentType) {
      throw new InvalidVideoAssetException("Only supported video files can be uploaded");
    }
  }

  private String determineExtension(String originalFilename, String contentType) {
    String extension = StringUtils.getFilenameExtension(originalFilename);
    if (extension != null && SUPPORTED_EXTENSIONS.contains(extension.toLowerCase(Locale.ROOT))) {
      return extension.toLowerCase(Locale.ROOT);
    }
    if (contentType != null && contentType.toLowerCase(Locale.ROOT).startsWith("video/")) {
      String mimeSubtype = contentType.substring("video/".length()).toLowerCase(Locale.ROOT);
      if (!mimeSubtype.isBlank() && SUPPORTED_EXTENSIONS.contains(mimeSubtype)) {
        return mimeSubtype;
      }
    }
    throw new InvalidVideoAssetException("Only supported video files can be uploaded");
  }

  private String extractOriginalFilename(MultipartFile file) {
    String originalFilename = file.getOriginalFilename();
    String filename = StringUtils.getFilename(originalFilename == null ? "" : originalFilename);
    if (filename == null || filename.isBlank()) {
      throw new InvalidVideoAssetException("Uploaded file is missing a filename");
    }
    return filename;
  }

  private Path ensureStorageDirectory() {
    Path storageDirectory = storageProperties.getDirectory();
    if (storageDirectory == null) {
      throw new VideoAssetProcessingException("Asset storage directory is not configured");
    }
    try {
      Files.createDirectories(storageDirectory);
      return storageDirectory;
    } catch (IOException exception) {
      throw new VideoAssetProcessingException("Unable to create the asset storage directory", exception);
    }
  }

  private void deleteQuietly(Path path) {
    try {
      Files.deleteIfExists(path);
    } catch (IOException ignored) {
      // Best effort cleanup after a failed upload.
    }
  }
}
