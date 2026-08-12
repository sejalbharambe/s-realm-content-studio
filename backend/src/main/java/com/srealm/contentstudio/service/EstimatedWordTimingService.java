package com.srealm.contentstudio.service;

import com.srealm.contentstudio.domain.SubtitleDisplayMode;
import com.srealm.contentstudio.domain.SubtitleSegment;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class EstimatedWordTimingService implements SubtitleTimingService {

  private static final double PREFERRED_MINIMUM_WORD_SECONDS = 0.12d;

  @Override
  public List<SubtitleCue> createCues(
      SubtitleDisplayMode displayMode, List<SubtitleSegment> subtitleSegments) {
    if (subtitleSegments == null || subtitleSegments.isEmpty()) {
      return List.of();
    }
    SubtitleDisplayMode effectiveMode =
        displayMode == null ? SubtitleDisplayMode.SENTENCE : displayMode;
    List<SubtitleCue> cues = new ArrayList<>();
    for (SubtitleSegment segment : subtitleSegments) {
      if (segment == null || segment.getText() == null || segment.getText().isBlank()) {
        continue;
      }
      if (segment.getEndTimeSeconds() <= segment.getStartTimeSeconds()) {
        continue;
      }
      if (effectiveMode == SubtitleDisplayMode.WORD_BY_WORD) {
        cues.addAll(estimateWords(segment));
      } else {
        cues.add(
            new SubtitleCue(
                segment.getStartTimeSeconds(), segment.getEndTimeSeconds(), segment.getText()));
      }
    }
    return List.copyOf(cues);
  }

  private List<SubtitleCue> estimateWords(SubtitleSegment segment) {
    List<String> words = wordsWithAttachedPunctuation(segment.getText());
    if (words.isEmpty()) {
      return List.of();
    }
    double start = segment.getStartTimeSeconds();
    double end = segment.getEndTimeSeconds();
    if (words.size() == 1) {
      return List.of(new SubtitleCue(start, end, words.get(0)));
    }

    double duration = end - start;
    double base =
        duration >= words.size() * PREFERRED_MINIMUM_WORD_SECONDS
            ? PREFERRED_MINIMUM_WORD_SECONDS
            : 0d;
    double weightedDuration = Math.max(0d, duration - base * words.size());
    double totalWeight = words.stream().mapToDouble(this::wordWeight).sum();
    List<SubtitleCue> cues = new ArrayList<>(words.size());
    double cursor = start;
    for (int index = 0; index < words.size(); index++) {
      double wordEnd =
          index == words.size() - 1
              ? end
              : Math.min(
                  end,
                  cursor + base + weightedDuration * wordWeight(words.get(index)) / totalWeight);
      cues.add(new SubtitleCue(cursor, wordEnd, words.get(index)));
      cursor = wordEnd;
    }
    return cues;
  }

  private double wordWeight(String word) {
    long lettersAndDigits = word.codePoints().filter(Character::isLetterOrDigit).count();
    return Math.max(1d, lettersAndDigits);
  }

  static List<String> wordsWithAttachedPunctuation(String text) {
    if (text == null || text.isBlank()) {
      return List.of();
    }
    List<String> words = new ArrayList<>();
    StringBuilder leadingPunctuation = new StringBuilder();
    for (String token : text.trim().split("\\s+")) {
      if (token.isBlank()) {
        continue;
      }
      boolean containsWordCharacter = token.codePoints().anyMatch(Character::isLetterOrDigit);
      if (containsWordCharacter) {
        words.add(leadingPunctuation + token);
        leadingPunctuation.setLength(0);
      } else if (words.isEmpty()) {
        leadingPunctuation.append(token);
      } else {
        int previous = words.size() - 1;
        words.set(previous, words.get(previous) + token);
      }
    }
    if (!leadingPunctuation.isEmpty() && !words.isEmpty()) {
      int previous = words.size() - 1;
      words.set(previous, words.get(previous) + leadingPunctuation);
    }
    return List.copyOf(words);
  }
}
