package com.srealm.contentstudio.service;

import static org.assertj.core.api.Assertions.assertThat;
import com.srealm.contentstudio.domain.SubtitlePosition;
import com.srealm.contentstudio.domain.SubtitleDisplayMode;
import com.srealm.contentstudio.domain.SubtitleSegment;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class AssSubtitleWriterTest {
  @Test
  void mapsFontColorsOutlineBoldBackgroundAndPositionsIntoAss(@TempDir Path tempDir) throws Exception {
    VideoRenderService service = new VideoRenderService(
        null, null, null, null, null, null, null, null, null, null,
        new EstimatedWordTimingService());
    for (var position : SubtitlePosition.values()) {
      SubtitleSegment segment = new SubtitleSegment(); segment.setText("Styled caption");
      segment.setStartTimeSeconds(0d); segment.setEndTimeSeconds(2d);
      Path output = tempDir.resolve(position + ".ass");
      service.writeSubtitleFile(output, List.of(segment), new VideoRenderService.RenderSubtitleStyle(
          "Georgia", 72, "#12ABEF", "#102030", 4.5, position, true, true, "#334455", 80));
      String ass = Files.readString(output);
      assertThat(ass).contains("Style: Default,Georgia,72,&H00EFAB12,&H000000FF,&H00302010,&H33554433,-1")
          .contains("3,4.500,0,").contains("Dialogue: 0,0:00:00.00,0:00:02.00");
      assertThat(ass).contains(position == SubtitlePosition.BOTTOM ? ",2,80,80,72,1" :
          position == SubtitlePosition.CENTER ? ",5,80,80,0,1" : ",8,80,80,72,1");
    }
  }

  @Test
  void wordModeWritesOneStyledDialogueEventPerWord(@TempDir Path tempDir) throws Exception {
    VideoRenderService service = new VideoRenderService(
        null, null, null, null, null, null, null, null, null, null,
        new EstimatedWordTimingService());
    SubtitleSegment segment = new SubtitleSegment();
    segment.setText("Hello, styled world.");
    segment.setStartTimeSeconds(1d);
    segment.setEndTimeSeconds(4d);
    Path output = tempDir.resolve("words.ass");
    var style = new VideoRenderService.RenderSubtitleStyle(
        "Georgia", 72, "#12ABEF", "#102030", 4.5,
        SubtitlePosition.TOP, true, true, "#334455", 80);

    service.writeSubtitleFile(
        output, List.of(segment), style, SubtitleDisplayMode.WORD_BY_WORD);

    String ass = Files.readString(output);
    assertThat(ass.lines().filter(line -> line.startsWith("Dialogue: 0,")).count()).isEqualTo(3);
    assertThat(ass).contains("Hello,").contains("styled").contains("world.")
        .contains("Style: Default,Georgia,72,&H00EFAB12")
        .contains(",8,80,80,72,1");
  }
}
