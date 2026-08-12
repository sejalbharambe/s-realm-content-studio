package com.srealm.contentstudio.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

class SubtitleSegmenterTest {

  private final SubtitleSegmenter subtitleSegmenter = new SubtitleSegmenter();

  @Test
  void segmentsStoryIntoReadableChunksDeterministically() {
    String story =
        "Once upon a time, the brave fox wandered home. The little bird watched from the tree. Night fell gently over the valley.";

    List<String> first = subtitleSegmenter.segmentStory(story);
    List<String> second = subtitleSegmenter.segmentStory(story);

    assertThat(first).isEqualTo(second);
    assertThat(first).isNotEmpty();
    assertThat(first.get(0)).startsWith("Once upon a time");
    assertThat(first.get(first.size() - 1)).contains("valley");
  }

  @Test
  void returnsNoSegmentsForAnEmptyStory() {
    assertThat(subtitleSegmenter.segmentStory("   ")).isEmpty();
  }

  @Test
  void distributesTimingAcrossTheNarrationWindow() {
    List<SubtitleSegmenter.TimedSubtitleSegment> segments =
        subtitleSegmenter.buildTimedSegments(
            "One sentence. Two sentence. Three sentence. Four sentence.", 60d);

    assertThat(segments).isNotEmpty();
    assertThat(segments.get(0).startTimeSeconds()).isEqualTo(0d);
    assertThat(segments.get(segments.size() - 1).endTimeSeconds()).isEqualTo(60d);

    double previousEnd = 0d;
    for (SubtitleSegmenter.TimedSubtitleSegment segment : segments) {
      assertThat(segment.startTimeSeconds()).isGreaterThanOrEqualTo(previousEnd);
      assertThat(segment.endTimeSeconds()).isGreaterThanOrEqualTo(segment.startTimeSeconds());
      previousEnd = segment.endTimeSeconds();
    }
  }
}
