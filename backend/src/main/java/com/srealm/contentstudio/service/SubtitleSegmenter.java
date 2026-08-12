package com.srealm.contentstudio.service;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

@Component
public class SubtitleSegmenter {

  private static final Pattern SENTENCE_BOUNDARY = Pattern.compile("(?<=[.!?])\\s+");
  private static final Pattern WHITESPACE = Pattern.compile("\\s+");
  private static final int TARGET_WORDS_PER_SEGMENT = 18;
  private static final int MAX_SENTENCES_PER_SEGMENT = 2;
  private static final int MAX_WORDS_PER_SEGMENT = 26;
  private static final int LONG_SENTENCE_WORD_LIMIT = 22;
  private static final int LONG_SENTENCE_CHUNK_WORDS = 16;

  public List<String> segmentStory(String storyText) {
    String normalizedStory = normalizeStory(storyText);
    if (normalizedStory.isBlank()) {
      return List.of();
    }

    List<String> sentences = splitSentences(normalizedStory);
    List<String> readablePhrases = expandLongSentences(sentences);
    return groupPhrases(readablePhrases);
  }

  public List<TimedSubtitleSegment> buildTimedSegments(String storyText, double narrationDurationSeconds) {
    List<String> segments = segmentStory(storyText);
    if (segments.isEmpty()) {
      return List.of();
    }

    double safeDuration = Math.max(0d, narrationDurationSeconds);
    int totalWords = segments.stream().mapToInt(this::countWords).sum();
    if (totalWords <= 0) {
      totalWords = segments.size();
    }

    List<TimedSubtitleSegment> timedSegments = new ArrayList<>(segments.size());
    double currentStart = 0d;
    for (int index = 0; index < segments.size(); index++) {
      String text = segments.get(index);
      double weightedDuration =
          index == segments.size() - 1
              ? Math.max(0d, safeDuration - currentStart)
              : safeDuration * Math.max(1, countWords(text)) / (double) totalWords;
      double end = index == segments.size() - 1 ? safeDuration : Math.min(safeDuration, currentStart + weightedDuration);
      if (end < currentStart) {
        end = currentStart;
      }
      timedSegments.add(new TimedSubtitleSegment(index + 1, text, currentStart, end));
      currentStart = end;
    }

    if (!timedSegments.isEmpty()) {
      TimedSubtitleSegment last = timedSegments.get(timedSegments.size() - 1);
      timedSegments.set(
          timedSegments.size() - 1,
          new TimedSubtitleSegment(
              last.sequenceOrder(),
              last.text(),
              last.startTimeSeconds(),
              Math.max(last.startTimeSeconds(), safeDuration)));
    }

    return timedSegments;
  }

  private String normalizeStory(String storyText) {
    if (storyText == null) {
      return "";
    }
    return WHITESPACE.matcher(storyText.trim()).replaceAll(" ");
  }

  private List<String> splitSentences(String storyText) {
    String[] rawSentences = SENTENCE_BOUNDARY.split(storyText);
    List<String> sentences = new ArrayList<>();
    for (String rawSentence : rawSentences) {
      String sentence = rawSentence.trim();
      if (!sentence.isBlank()) {
        sentences.add(sentence);
      }
    }
    if (sentences.isEmpty() && !storyText.isBlank()) {
      sentences.add(storyText.trim());
    }
    return sentences;
  }

  private List<String> expandLongSentences(List<String> sentences) {
    List<String> phrases = new ArrayList<>();
    for (String sentence : sentences) {
      if (countWords(sentence) <= LONG_SENTENCE_WORD_LIMIT) {
        phrases.add(sentence);
        continue;
      }

      String[] words = WHITESPACE.split(sentence.trim());
      StringBuilder current = new StringBuilder();
      int currentCount = 0;
      for (String word : words) {
        if (currentCount > 0) {
          current.append(' ');
        }
        current.append(word);
        currentCount += 1;
        if (currentCount >= LONG_SENTENCE_CHUNK_WORDS) {
          phrases.add(current.toString().trim());
          current = new StringBuilder();
          currentCount = 0;
        }
      }
      if (currentCount > 0) {
        phrases.add(current.toString().trim());
      }
    }
    return phrases;
  }

  private List<String> groupPhrases(List<String> phrases) {
    List<String> grouped = new ArrayList<>();
    List<String> current = new ArrayList<>();
    int currentWordCount = 0;

    for (String phrase : phrases) {
      int phraseWords = Math.max(1, countWords(phrase));
      boolean shouldStartNewGroup =
          !current.isEmpty()
              && (current.size() >= MAX_SENTENCES_PER_SEGMENT
                  || currentWordCount + phraseWords > MAX_WORDS_PER_SEGMENT
                  || (currentWordCount >= TARGET_WORDS_PER_SEGMENT && phraseWords > 4));

      if (shouldStartNewGroup) {
        grouped.add(String.join(" ", current).trim());
        current = new ArrayList<>();
        currentWordCount = 0;
      }

      current.add(phrase);
      currentWordCount += phraseWords;
    }

    if (!current.isEmpty()) {
      grouped.add(String.join(" ", current).trim());
    }

    return grouped;
  }

  private int countWords(String text) {
    if (text == null || text.isBlank()) {
      return 0;
    }
    return (int) WHITESPACE.splitAsStream(text.trim()).filter(token -> !token.isBlank()).count();
  }

  public record TimedSubtitleSegment(
      int sequenceOrder, String text, double startTimeSeconds, double endTimeSeconds) {

    public TimedSubtitleSegment {
      text = text == null ? "" : text.trim();
      startTimeSeconds = roundToMillis(startTimeSeconds);
      endTimeSeconds = roundToMillis(endTimeSeconds);
    }

    private static double roundToMillis(double value) {
      return Math.max(0d, Math.round(value * 1000d) / 1000d);
    }
  }
}
