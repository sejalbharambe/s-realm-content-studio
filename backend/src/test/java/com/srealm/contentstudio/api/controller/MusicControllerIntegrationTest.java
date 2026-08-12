package com.srealm.contentstudio.api.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.srealm.contentstudio.repository.MusicAssetRepository;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class MusicControllerIntegrationTest {

  private static final Path MUSIC_DIR = createMusicDirectory();
  @Autowired private MockMvc mockMvc;
  @Autowired private MusicAssetRepository repository;

  @DynamicPropertySource
  static void properties(DynamicPropertyRegistry registry) {
    registry.add("app.music-storage.directory", () -> MUSIC_DIR.toString());
  }

  @Test
  void uploadsListsStreamsGetsAndDeletesMusic(@TempDir Path tempDir) throws Exception {
    Path source = createAudio(tempDir.resolve("calm.wav"), 1.2d);
    MockMultipartFile file =
        new MockMultipartFile("file", "calm.wav", "audio/wav", Files.readAllBytes(source));

    String response =
        mockMvc.perform(multipart("/api/music").file(file))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.originalFilename").value("calm.wav"))
            .andExpect(jsonPath("$.durationSeconds").isNumber())
            .andExpect(jsonPath("$.format").isNotEmpty())
            .andReturn().getResponse().getContentAsString();
    long id = new com.fasterxml.jackson.databind.ObjectMapper().readTree(response).path("id").asLong();

    mockMvc.perform(get("/api/music"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].id").value(id));
    mockMvc.perform(get("/api/music/" + id))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.fileSize").isNumber());
    mockMvc.perform(get("/api/music/" + id + "/stream"))
        .andExpect(status().isOk())
        .andExpect(content().contentType(MediaType.valueOf("audio/wav")));

    Path stored = Path.of(repository.findById(id).orElseThrow().getStoredPath());
    assertThat(Files.isRegularFile(stored)).isTrue();
    mockMvc.perform(delete("/api/music/" + id)).andExpect(status().isNoContent());
    assertThat(repository.existsById(id)).isFalse();
    assertThat(Files.exists(stored)).isFalse();
  }

  @Test
  void rejectsUnsupportedAndCorruptMusic() throws Exception {
    mockMvc.perform(multipart("/api/music").file(
            new MockMultipartFile("file", "notes.txt", "text/plain", "not music".getBytes())))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("INVALID_MUSIC"));

    mockMvc.perform(multipart("/api/music").file(
            new MockMultipartFile("file", "broken.mp3", "audio/mpeg", "not an mp3".getBytes())))
        .andExpect(status().isUnprocessableEntity())
        .andExpect(jsonPath("$.code").value("MUSIC_PROCESSING_FAILED"));
  }

  private Path createAudio(Path path, double duration) throws Exception {
    Process process = new ProcessBuilder(List.of(
        "ffmpeg", "-y", "-f", "lavfi", "-i", "sine=frequency=440:duration=" + duration,
        "-c:a", "pcm_s16le", path.toString())).redirectErrorStream(true).start();
    String output = new String(process.getInputStream().readAllBytes());
    if (!process.waitFor(30, java.util.concurrent.TimeUnit.SECONDS) || process.exitValue() != 0) {
      throw new IllegalStateException(output);
    }
    return path;
  }

  private static Path createMusicDirectory() {
    try { return Files.createTempDirectory("music-api-test-"); }
    catch (IOException exception) { throw new IllegalStateException(exception); }
  }
}
