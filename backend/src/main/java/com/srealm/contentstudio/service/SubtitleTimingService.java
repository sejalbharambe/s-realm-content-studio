package com.srealm.contentstudio.service;

import com.srealm.contentstudio.domain.SubtitleDisplayMode;
import com.srealm.contentstudio.domain.SubtitleSegment;
import java.util.List;

public interface SubtitleTimingService {
  List<SubtitleCue> createCues(
      SubtitleDisplayMode displayMode, List<SubtitleSegment> subtitleSegments);
}
