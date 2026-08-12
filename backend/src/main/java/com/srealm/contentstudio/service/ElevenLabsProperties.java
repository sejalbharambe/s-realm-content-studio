package com.srealm.contentstudio.service;

import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Component;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Component
@ConfigurationProperties(prefix = "app.elevenlabs")
public class ElevenLabsProperties {

  private String apiKey;
  private String modelId = "eleven_multilingual_v2";
  private String previewText =
      "Welcome to S-Realm Visuals. This is a preview of my storytelling voice.";
  private String previewOutputFormat = "mp3_44100_128";
  private String narrationOutputFormat = "mp3_44100_128";
  private List<Voice> voices = new ArrayList<>();

  public String getApiKey() {
    return apiKey;
  }

  public void setApiKey(String apiKey) {
    this.apiKey = apiKey;
  }

  public String getModelId() {
    return modelId;
  }

  public void setModelId(String modelId) {
    this.modelId = modelId;
  }

  public String getPreviewText() {
    return previewText;
  }

  public void setPreviewText(String previewText) {
    this.previewText = previewText;
  }

  public String getPreviewOutputFormat() {
    return previewOutputFormat;
  }

  public void setPreviewOutputFormat(String previewOutputFormat) {
    this.previewOutputFormat = previewOutputFormat;
  }

  public String getNarrationOutputFormat() {
    return narrationOutputFormat;
  }

  public void setNarrationOutputFormat(String narrationOutputFormat) {
    this.narrationOutputFormat = narrationOutputFormat;
  }

  public List<Voice> getVoices() {
    return voices;
  }

  public void setVoices(List<Voice> voices) {
    this.voices = voices == null ? new ArrayList<>() : voices;
  }

  public boolean hasApiKey() {
    return apiKey != null && !apiKey.isBlank();
  }

  public static class Voice {

    private String id;
    private String displayName;
    private String gender;
    private String language;

    public String getId() {
      return id;
    }

    public void setId(String id) {
      this.id = id;
    }

    public String getDisplayName() {
      return displayName;
    }

    public void setDisplayName(String displayName) {
      this.displayName = displayName;
    }

    public String getGender() {
      return gender;
    }

    public void setGender(String gender) {
      this.gender = gender;
    }

    public String getLanguage() {
      return language;
    }

    public void setLanguage(String language) {
      this.language = language;
    }
  }
}
