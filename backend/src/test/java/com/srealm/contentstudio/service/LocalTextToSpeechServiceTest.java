package com.srealm.contentstudio.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.srealm.contentstudio.domain.VideoProject;
import com.srealm.contentstudio.service.exception.StoryTextEmptyException;
import com.srealm.contentstudio.service.exception.TtsVoiceNotFoundException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LocalTextToSpeechServiceTest {

  @TempDir Path tempDir;

  @Test
  void listsAvailableLocalVoices() {
    LocalTtsVoiceCatalogService catalog = createCatalog("LOCAL");
    assertThat(catalog.listVoices()).isNotEmpty();
    assertThat(catalog.listVoices()).anySatisfy(voice -> assertThat(voice.provider()).isEqualTo("LOCAL"));
  }

  @Test
  void generatesRealNarrationAudio() throws Exception {
    LocalTextToSpeechService service = createService("LOCAL");

    TextToSpeechGenerationResult result = service.generateNarration(sampleProject(), "kevin16");

    assertThat(result.state()).isEqualTo(VoiceGenerationState.READY);
    assertThat(result.selectedVoice()).isEqualTo("kevin16");
    assertThat(result.audioPath()).isNotNull();
    assertThat(Files.exists(result.audioPath())).isTrue();
    assertThat(Files.size(result.audioPath())).isPositive();

    AudioMetadataExtractor extractor = new AudioMetadataExtractor(new ObjectMapper());
    AudioMetadata metadata = extractor.extract(result.audioPath());
    assertThat(metadata.durationSeconds()).isPositive();
    assertThat(metadata.format()).isNotBlank();
  }

  @Test
  void rejectsUnknownVoice() {
    LocalTextToSpeechService service = createService("LOCAL");

    assertThatThrownBy(() -> service.generateNarration(sampleProject(), "missing-voice"))
        .isInstanceOf(TtsVoiceNotFoundException.class)
        .hasMessageContaining("Unknown local voice");
  }

  @Test
  void rejectsEmptyStoryText() {
    LocalTextToSpeechService service = createService("LOCAL");
    VideoProject project = sampleProject();
    project.setStoryText("   ");

    assertThatThrownBy(() -> service.generateNarration(project, "kevin16"))
        .isInstanceOf(StoryTextEmptyException.class)
        .hasMessageContaining("empty");
  }

  @Test
  void stillGeneratesLocalNarrationWhenTheConfiguredProviderIsElevenLabs() throws Exception {
    LocalTextToSpeechService service = createService("ELEVENLABS");

    TextToSpeechGenerationResult result = service.generateNarration(sampleProject(), "kevin16");

    assertThat(result.state()).isEqualTo(VoiceGenerationState.READY);
    assertThat(Files.exists(result.audioPath())).isTrue();
  }

  private LocalTextToSpeechService createService(String provider) {
    TtsProperties properties = new TtsProperties();
    properties.setProvider(provider);
    properties.setWorkingDirectory(tempDir);
    properties.setDefaultVoiceId("kevin16");
    return new LocalTextToSpeechService(properties, createCatalog(provider));
  }

  private LocalTtsVoiceCatalogService createCatalog(String provider) {
    TtsProperties properties = new TtsProperties();
    properties.setProvider(provider);
    properties.setWorkingDirectory(tempDir);
    properties.setDefaultVoiceId("kevin16");
    return new LocalTtsVoiceCatalogService(properties);
  }

  private VideoProject sampleProject() {
    VideoProject project = new VideoProject();
    project.setId(1L);
    project.setProjectName("Test project");
    project.setStoryText("A short local narration test. This ensures the FreeTTS engine writes a real WAV file.");
    return project;
  }
}
