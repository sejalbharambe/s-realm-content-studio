package com.srealm.contentstudio.service;

import static org.assertj.core.api.Assertions.assertThat;
import com.srealm.contentstudio.domain.TransitionType;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class VideoTransitionFilterTest {
  @ParameterizedTest
  @EnumSource(value = TransitionType.class, names = "NONE", mode = EnumSource.Mode.EXCLUDE)
  void installedFfmpegAcceptsEveryConfiguredTransition(TransitionType transition) throws Exception {
    VideoRenderService service = new VideoRenderService(
        null, null, null, null, null, null, null, null, null, null,
        new EstimatedWordTimingService());
    String filter = "[0:v][1:v]xfade=" + service.xfadeOptions(transition) + ":duration=0.2:offset=0.3[v]";
    List<String> command = List.of("ffmpeg", "-hide_banner", "-loglevel", "error",
        "-f", "lavfi", "-i", "color=red:s=64x64:d=0.6:r=25",
        "-f", "lavfi", "-i", "color=blue:s=64x64:d=0.6:r=25",
        "-filter_complex", filter, "-map", "[v]", "-f", "null", "-");
    Process process = new ProcessBuilder(command).start();
    String stderr;
    try (InputStream input = process.getErrorStream()) { stderr = new String(input.readAllBytes(), StandardCharsets.UTF_8); }
    assertThat(process.waitFor(20, TimeUnit.SECONDS)).isTrue();
    assertThat(process.exitValue()).withFailMessage(stderr).isZero();
  }
}
