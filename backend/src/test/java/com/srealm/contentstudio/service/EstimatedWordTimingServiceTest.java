package com.srealm.contentstudio.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.srealm.contentstudio.domain.SubtitleDisplayMode;
import com.srealm.contentstudio.domain.SubtitleSegment;
import java.util.List;
import org.junit.jupiter.api.Test;

class EstimatedWordTimingServiceTest {

  private final EstimatedWordTimingService service = new EstimatedWordTimingService();

  @Test
  void sentenceModePreservesTheOriginalTextAndTiming() {
    SubtitleSegment segment = segment(3.25d, 7.75d, "  Keep   the original phrase.  ");

    assertThat(service.createCues(SubtitleDisplayMode.SENTENCE, List.of(segment)))
        .containsExactly(new SubtitleCue(3.25d, 7.75d, "  Keep   the original phrase.  "));
  }

  @Test
  void wordModeWeightsDurationsAndEndsExactlyAtTheParentEnd() {
    SubtitleSegment segment = segment(0d, 2.4d, "The project currently works");
    List<SubtitleCue> cues =
        service.createCues(SubtitleDisplayMode.WORD_BY_WORD, List.of(segment));

    assertThat(cues).extracting(SubtitleCue::text)
        .containsExactly("The", "project", "currently", "works");
    assertThat(cues.get(2).endTimeSeconds() - cues.get(2).startTimeSeconds())
        .isGreaterThan(cues.get(0).endTimeSeconds() - cues.get(0).startTimeSeconds());
    assertThat(cues.get(0).startTimeSeconds()).isZero();
    assertThat(cues.get(cues.size() - 1).endTimeSeconds()).isEqualTo(2.4d);
    for (int index = 1; index < cues.size(); index++) {
      assertThat(cues.get(index).startTimeSeconds())
          .isEqualTo(cues.get(index - 1).endTimeSeconds());
    }
  }

  @Test
  void oneWordAndVeryShortSegmentsStayInsideTheirParentWindow() {
    List<SubtitleCue> oneWord = service.createCues(
        SubtitleDisplayMode.WORD_BY_WORD, List.of(segment(4d, 4.03d, "Extraordinary!")));
    assertThat(oneWord).containsExactly(new SubtitleCue(4d, 4.03d, "Extraordinary!"));

    List<SubtitleCue> shortCues = service.createCues(
        SubtitleDisplayMode.WORD_BY_WORD, List.of(segment(8d, 8.05d, "a longword")));
    assertThat(shortCues).allSatisfy(cue -> {
      assertThat(cue.startTimeSeconds()).isGreaterThanOrEqualTo(8d);
      assertThat(cue.endTimeSeconds()).isLessThanOrEqualTo(8.05d);
    });
    assertThat(shortCues.get(1).endTimeSeconds()).isEqualTo(8.05d);
  }

  @Test
  void punctuationAndQuotesAreNeverSeparateEvents() {
    List<SubtitleCue> cues = service.createCues(
        SubtitleDisplayMode.WORD_BY_WORD,
        List.of(segment(0d, 2d, "\" Hello ,   world . \"")));

    assertThat(cues).extracting(SubtitleCue::text).containsExactly("\"Hello,", "world.\"");
  }

  @Test
  void skipsEmptyAndInvalidSegmentsAndHandlesLongSentences() {
    SubtitleSegment blank = segment(0d, 1d, "   ");
    SubtitleSegment invalid = segment(2d, 2d, "ignored");
    SubtitleSegment longSentence = segment(10d, 20d, "one two three four five six seven eight nine ten");

    List<SubtitleCue> cues = service.createCues(
        SubtitleDisplayMode.WORD_BY_WORD, List.of(blank, invalid, longSentence));

    assertThat(cues).hasSize(10);
    assertThat(cues.get(0).startTimeSeconds()).isEqualTo(10d);
    assertThat(cues.get(9).endTimeSeconds()).isEqualTo(20d);
  }

  private SubtitleSegment segment(double start, double end, String text) {
    SubtitleSegment segment = new SubtitleSegment();
    segment.setStartTimeSeconds(start);
    segment.setEndTimeSeconds(end);
    segment.setText(text);
    return segment;
  }
}
