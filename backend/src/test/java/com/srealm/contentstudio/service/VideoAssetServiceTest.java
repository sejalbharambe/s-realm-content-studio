package com.srealm.contentstudio.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;

import com.srealm.contentstudio.api.dto.VideoAssetResponse;
import com.srealm.contentstudio.domain.VideoAsset;
import com.srealm.contentstudio.repository.VideoAssetRepository;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;
import java.util.stream.Stream;

class VideoAssetServiceTest {

  @TempDir Path tempDir;

  @Test
  void storesAndReturnsAssetMetadata() throws IOException {
    VideoAssetRepository repository = org.mockito.Mockito.mock(VideoAssetRepository.class);
    VideoMetadataExtractor extractor = org.mockito.Mockito.mock(VideoMetadataExtractor.class);
    AssetStorageProperties properties = new AssetStorageProperties();
    properties.setDirectory(tempDir);

    given(extractor.extract(any())).willReturn(new VideoMetadata(12.34, 1920, 1080));
    given(repository.save(any()))
        .willAnswer(
            invocation -> {
              VideoAsset asset = invocation.getArgument(0);
              asset.setId(5L);
              asset.setCreatedAt(Instant.parse("2026-08-07T10:00:00Z"));
              return asset;
            });

    VideoAssetService service = new VideoAssetService(repository, properties, extractor);
    MockMultipartFile file =
        new MockMultipartFile("file", "sample.mp4", "video/mp4", new byte[] {1, 2, 3, 4});

    VideoAssetResponse response = service.uploadAsset(file);

    assertThat(response.id()).isEqualTo(5L);
    assertThat(response.durationSeconds()).isEqualTo(12.34);
    try (Stream<Path> files = Files.list(tempDir)) {
      assertThat(files).hasSize(1);
    }
    verify(repository).save(any());
  }
}
