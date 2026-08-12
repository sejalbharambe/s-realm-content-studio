package com.srealm.contentstudio.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import com.fasterxml.jackson.databind.ObjectMapper;

class AudioMetadataExtractorTest {

  @Test
  void extractsDurationAndFormat(@TempDir Path tempDir) throws Exception {
    Path audioFile = tempDir.resolve("sample.wav");
    Process process =
        new ProcessBuilder(
                "ffmpeg",
                "-f",
                "lavfi",
                "-i",
                "sine=frequency=1000:duration=1",
                "-c:a",
                "pcm_s16le",
                "-y",
                audioFile.toAbsolutePath().toString())
            .redirectErrorStream(true)
            .start();

    assertThat(process.waitFor()).isZero();

    AudioMetadataExtractor extractor = new AudioMetadataExtractor(new ObjectMapper());
    AudioMetadata metadata = extractor.extract(audioFile);

    assertThat(metadata.durationSeconds()).isBetween(0.9, 1.2);
    assertThat(metadata.format()).contains("wav");
  }
}
