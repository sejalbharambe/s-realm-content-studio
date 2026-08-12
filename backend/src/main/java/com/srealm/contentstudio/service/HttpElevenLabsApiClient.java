package com.srealm.contentstudio.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.srealm.contentstudio.service.exception.TextToSpeechUnavailableException;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import org.springframework.stereotype.Service;

@Service
public class HttpElevenLabsApiClient implements ElevenLabsApiClient {

  private static final URI BASE_URI = URI.create("https://api.elevenlabs.io");

  private final ElevenLabsProperties elevenLabsProperties;
  private final ObjectMapper objectMapper;
  private final HttpClient httpClient;

  public HttpElevenLabsApiClient(ElevenLabsProperties elevenLabsProperties, ObjectMapper objectMapper) {
    this.elevenLabsProperties = elevenLabsProperties;
    this.objectMapper = objectMapper;
    this.httpClient =
        HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(15)).build();
  }

  @Override
  public byte[] generateSpeech(String voiceId, String text, String modelId, String outputFormat) {
    if (!elevenLabsProperties.hasApiKey()) {
      throw new TextToSpeechUnavailableException("ElevenLabs API key is not configured");
    }

    try {
      HttpRequest request =
          HttpRequest.newBuilder()
              .uri(
                  BASE_URI.resolve(
                      "/v1/text-to-speech/"
                          + URLEncoder.encode(voiceId, StandardCharsets.UTF_8)
                          + "?output_format="
                          + URLEncoder.encode(outputFormat, StandardCharsets.UTF_8)))
              .timeout(Duration.ofSeconds(60))
              .header("xi-api-key", elevenLabsProperties.getApiKey())
              .header("Content-Type", "application/json")
              .header("Accept", "audio/mpeg")
              .POST(
                  HttpRequest.BodyPublishers.ofString(
                      objectMapper.writeValueAsString(
                          new ElevenLabsSpeechRequest(text, modelId))))
              .build();

      HttpResponse<byte[]> response =
          httpClient.send(request, HttpResponse.BodyHandlers.ofByteArray());
      int statusCode = response.statusCode();
      if (statusCode >= 200 && statusCode < 300) {
        return response.body();
      }

      throw new ElevenLabsApiException(statusCode, extractSafeMessage(response.body()));
    } catch (InterruptedException exception) {
      Thread.currentThread().interrupt();
      throw new TextToSpeechUnavailableException("ElevenLabs request was interrupted", exception);
    } catch (IOException exception) {
      throw new TextToSpeechUnavailableException("Unable to contact ElevenLabs", exception);
    }
  }

  private String extractSafeMessage(byte[] body) {
    if (body == null || body.length == 0) {
      return "ElevenLabs returned an empty error response";
    }

    String raw = new String(body, StandardCharsets.UTF_8);
    try {
      JsonNode root = objectMapper.readTree(raw);
      if (root.hasNonNull("detail")) {
        JsonNode detail = root.get("detail");
        if (detail.isTextual()) {
          return detail.asText();
        }
        if (detail.hasNonNull("message")) {
          return detail.get("message").asText();
        }
      }
      if (root.hasNonNull("message")) {
        return root.get("message").asText();
      }
      if (root.hasNonNull("error")) {
        return root.get("error").asText();
      }
    } catch (Exception ignored) {
      // Fall through to a sanitized text summary.
    }

    return raw.length() > 200 ? raw.substring(0, 200) : raw;
  }

  private record ElevenLabsSpeechRequest(String text, String model_id) {
    private ElevenLabsSpeechRequest {
      if (text == null) {
        text = "";
      }
      if (model_id == null || model_id.isBlank()) {
        model_id = "eleven_multilingual_v2";
      }
    }
  }
}
