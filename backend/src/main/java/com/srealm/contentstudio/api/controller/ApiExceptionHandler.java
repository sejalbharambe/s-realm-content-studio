package com.srealm.contentstudio.api.controller;

import com.srealm.contentstudio.api.dto.ErrorResponse;
import com.srealm.contentstudio.service.exception.InvalidVideoAssetException;
import com.srealm.contentstudio.service.exception.InvalidMusicAssetException;
import com.srealm.contentstudio.service.exception.MusicAssetNotFoundException;
import com.srealm.contentstudio.service.exception.MusicAssetProcessingException;
import com.srealm.contentstudio.service.exception.GeneratedVideoNotFoundException;
import com.srealm.contentstudio.service.exception.NarrationAudioNotFoundException;
import com.srealm.contentstudio.service.exception.StoryTextEmptyException;
import com.srealm.contentstudio.service.exception.TextToSpeechGenerationException;
import com.srealm.contentstudio.service.exception.TextToSpeechUnavailableException;
import com.srealm.contentstudio.service.exception.SubtitleSegmentNotFoundException;
import com.srealm.contentstudio.service.exception.SubtitleStyleException;
import com.srealm.contentstudio.service.exception.TransitionSettingsException;
import com.srealm.contentstudio.service.exception.TtsVoiceNotFoundException;
import com.srealm.contentstudio.service.exception.VideoProjectBackgroundNotFoundException;
import com.srealm.contentstudio.service.exception.VideoAssetNotFoundException;
import com.srealm.contentstudio.service.exception.VideoAssetProcessingException;
import com.srealm.contentstudio.service.exception.VideoRenderException;
import com.srealm.contentstudio.service.exception.VideoProjectNotFoundException;
import com.srealm.contentstudio.service.exception.WeeklyBatchException;
import com.srealm.contentstudio.service.exception.YoutubePublishingException;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.validation.FieldError;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

@RestControllerAdvice
public class ApiExceptionHandler {

  private static final Logger LOGGER = LoggerFactory.getLogger(ApiExceptionHandler.class);

  @ExceptionHandler(MusicAssetNotFoundException.class)
  public ResponseEntity<ErrorResponse> handleMusicNotFound(
      MusicAssetNotFoundException exception, HttpServletRequest request) {
    return error(HttpStatus.NOT_FOUND, "MUSIC_NOT_FOUND", exception.getMessage(), request.getRequestURI());
  }

  @ExceptionHandler(InvalidMusicAssetException.class)
  public ResponseEntity<ErrorResponse> handleInvalidMusic(
      InvalidMusicAssetException exception, HttpServletRequest request) {
    return error(HttpStatus.BAD_REQUEST, "INVALID_MUSIC", exception.getMessage(), request.getRequestURI());
  }

  @ExceptionHandler(MusicAssetProcessingException.class)
  public ResponseEntity<ErrorResponse> handleMusicProcessing(
      MusicAssetProcessingException exception, HttpServletRequest request) {
    return error(HttpStatus.UNPROCESSABLE_ENTITY, "MUSIC_PROCESSING_FAILED", exception.getMessage(), request.getRequestURI());
  }

  @ExceptionHandler(VideoAssetNotFoundException.class)
  public ResponseEntity<ErrorResponse> handleNotFound(VideoAssetNotFoundException exception, HttpServletRequest request) {
    return error(HttpStatus.NOT_FOUND, "ASSET_NOT_FOUND", exception.getMessage(), request.getRequestURI());
  }

  @ExceptionHandler({VideoProjectNotFoundException.class, NarrationAudioNotFoundException.class})
  public ResponseEntity<ErrorResponse> handleProjectNotFound(RuntimeException exception, HttpServletRequest request) {
    String code = exception instanceof NarrationAudioNotFoundException ? "NARRATION_NOT_FOUND" : "PROJECT_NOT_FOUND";
    return error(HttpStatus.NOT_FOUND, code, exception.getMessage(), request.getRequestURI());
  }

  @ExceptionHandler(VideoProjectBackgroundNotFoundException.class)
  public ResponseEntity<ErrorResponse> handleBackgroundNotFound(
      VideoProjectBackgroundNotFoundException exception, HttpServletRequest request) {
    return error(HttpStatus.NOT_FOUND, "BACKGROUND_NOT_FOUND", exception.getMessage(), request.getRequestURI());
  }

  @ExceptionHandler(SubtitleSegmentNotFoundException.class)
  public ResponseEntity<ErrorResponse> handleSubtitleNotFound(
      SubtitleSegmentNotFoundException exception, HttpServletRequest request) {
    return error(HttpStatus.NOT_FOUND, "SUBTITLE_SEGMENT_NOT_FOUND", exception.getMessage(), request.getRequestURI());
  }

  @ExceptionHandler(GeneratedVideoNotFoundException.class)
  public ResponseEntity<ErrorResponse> handleGeneratedVideoNotFound(
      GeneratedVideoNotFoundException exception, HttpServletRequest request) {
    return error(HttpStatus.NOT_FOUND, "GENERATED_VIDEO_NOT_FOUND", exception.getMessage(), request.getRequestURI());
  }

  @ExceptionHandler({InvalidVideoAssetException.class, MaxUploadSizeExceededException.class})
  public ResponseEntity<ErrorResponse> handleBadRequest(RuntimeException exception, HttpServletRequest request) {
    String message =
        exception instanceof MaxUploadSizeExceededException
            ? "The uploaded file is too large"
            : exception.getMessage();
    return error(HttpStatus.BAD_REQUEST, "INVALID_VIDEO_ASSET", message, request.getRequestURI());
  }

  @ExceptionHandler(VideoAssetProcessingException.class)
  public ResponseEntity<ErrorResponse> handleProcessing(
      VideoAssetProcessingException exception, HttpServletRequest request) {
    return error(HttpStatus.UNPROCESSABLE_ENTITY, "VIDEO_METADATA_ERROR", exception.getMessage(), request.getRequestURI());
  }

  @ExceptionHandler({
    StoryTextEmptyException.class,
    TtsVoiceNotFoundException.class,
    TextToSpeechGenerationException.class
  })
  public ResponseEntity<ErrorResponse> handleTextToSpeech(
      RuntimeException exception, HttpServletRequest request) {
    HttpStatus status =
        exception instanceof TextToSpeechGenerationException
            ? HttpStatus.UNPROCESSABLE_ENTITY
            : HttpStatus.BAD_REQUEST;
    String code =
        exception instanceof StoryTextEmptyException
            ? "STORY_TEXT_EMPTY"
            : exception instanceof TtsVoiceNotFoundException
                ? "TTS_VOICE_NOT_FOUND"
                : "TTS_GENERATION_FAILED";
    return error(status, code, exception.getMessage(), request.getRequestURI());
  }

  @ExceptionHandler(TextToSpeechUnavailableException.class)
  public ResponseEntity<ErrorResponse> handleTextToSpeechUnavailable(
      TextToSpeechUnavailableException exception, HttpServletRequest request) {
    return error(HttpStatus.SERVICE_UNAVAILABLE, "TTS_UNAVAILABLE", exception.getMessage(), request.getRequestURI());
  }

  @ExceptionHandler(VideoRenderException.class)
  public ResponseEntity<ErrorResponse> handleRender(VideoRenderException exception, HttpServletRequest request) {
    return error(HttpStatus.UNPROCESSABLE_ENTITY, "VIDEO_RENDER_FAILED", exception.getMessage(), request.getRequestURI());
  }

  @ExceptionHandler(TransitionSettingsException.class)
  public ResponseEntity<ErrorResponse> handleTransitionSettings(
      TransitionSettingsException exception, HttpServletRequest request) {
    return error(HttpStatus.BAD_REQUEST, "TRANSITION_SETTINGS_INVALID", exception.getMessage(), request.getRequestURI());
  }

  @ExceptionHandler(SubtitleStyleException.class)
  public ResponseEntity<ErrorResponse> handleSubtitleStyle(
      SubtitleStyleException exception, HttpServletRequest request) {
    return error(HttpStatus.BAD_REQUEST, "SUBTITLE_STYLE_INVALID", exception.getMessage(), request.getRequestURI());
  }

  @ExceptionHandler(WeeklyBatchException.class)
  public ResponseEntity<ErrorResponse> handleWeeklyBatch(
      WeeklyBatchException exception, HttpServletRequest request) {
    return error(HttpStatus.BAD_REQUEST, "WEEKLY_BATCH_INVALID", exception.getMessage(), request.getRequestURI());
  }

  @ExceptionHandler(YoutubePublishingException.class)
  public ResponseEntity<ErrorResponse> handleYoutubePublishing(
      YoutubePublishingException exception, HttpServletRequest request) {
    return error(HttpStatus.BAD_REQUEST, "YOUTUBE_PUBLISHING_INVALID", exception.getMessage(), request.getRequestURI());
  }

  @ExceptionHandler(MethodArgumentNotValidException.class)
  public ResponseEntity<ErrorResponse> handleValidation(MethodArgumentNotValidException exception, HttpServletRequest request) {
    String message =
        exception.getBindingResult().getFieldErrors().stream()
            .findFirst()
            .map(FieldError::getDefaultMessage)
            .orElse("The request is invalid");
    return error(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", message, request.getRequestURI());
  }

  @ExceptionHandler(HttpMessageNotReadableException.class)
  public ResponseEntity<ErrorResponse> handleUnreadableRequest(
      HttpMessageNotReadableException exception, HttpServletRequest request) {
    return error(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "The request contains an unsupported or malformed value", request.getRequestURI());
  }

  @ExceptionHandler(Exception.class)
  public ResponseEntity<ErrorResponse> handleFallback(Exception exception, HttpServletRequest request) {
    LOGGER.error(
        "Unhandled exception while processing {} {}",
        request.getMethod(),
        request.getRequestURI(),
        exception);
    return error(HttpStatus.INTERNAL_SERVER_ERROR, "INTERNAL_SERVER_ERROR", "An unexpected error occurred", request.getRequestURI());
  }

  private ResponseEntity<ErrorResponse> error(
      HttpStatus status, String code, String message, String path) {
    return ResponseEntity.status(status)
        .body(new ErrorResponse(code, message, Instant.now(), path));
  }
}
