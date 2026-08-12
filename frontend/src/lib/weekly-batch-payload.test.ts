import assert from "node:assert/strict";
import test from "node:test";

import { TRANSITION_OPTIONS } from "./transition-catalog.ts";
import { buildWeeklyBatchPayload, type WeeklyBatchPayloadInput } from "./weekly-batch-payload.ts";

const expectedValues = [
  "NONE", "CROSSFADE", "FADE", "DISSOLVE", "WIPE_LEFT", "WIPE_RIGHT",
  "SLIDE_LEFT", "SLIDE_RIGHT", "ZOOM_IN", "ZOOM_OUT",
];

function input(transitionType: WeeklyBatchPayloadInput["transitionType"]): WeeklyBatchPayloadInput {
  return {
    name: "Weekly Production",
    weekStartDate: "2026-08-10",
    defaultVoice: "piper:en_US-amy-medium",
    stories: [1, 2, 3, 4].map(index => ({ text: `Story ${index}`, voiceOverride: null })),
    subtitleDisplayMode: "WORD_BY_WORD",
    subtitleFontFamily: "Segoe UI",
    subtitleFontSize: 48,
    subtitleTextColor: "#FFFFFF",
    subtitleOutlineColor: "#000000",
    subtitleOutlineWidth: 2,
    subtitlePosition: "CENTER",
    subtitleBold: false,
    subtitleBackgroundEnabled: false,
    subtitleBackgroundColor: "#000000",
    subtitleBackgroundOpacity: 65,
    transitionType,
    transitionDurationSeconds: 0.4,
    narrationVolumePercent: 100,
    originalAudioVolumePercent: 15,
    muteOriginalAudio: false,
  };
}

test("shared transition catalog contains exact backend values and friendly labels", () => {
  assert.deepEqual(TRANSITION_OPTIONS.map(option => option.value), expectedValues);
  assert.equal(TRANSITION_OPTIONS.find(option => option.value === "ZOOM_IN")?.label, "Zoom In");
  assert.equal(TRANSITION_OPTIONS.find(option => option.value === "WIPE_RIGHT")?.label, "Wipe Right");
  assert.ok(TRANSITION_OPTIONS.filter(option => option.value !== "NONE").every(option => option.timed));
  assert.equal(TRANSITION_OPTIONS.find(option => option.value === "NONE")?.timed, false);
});

for (const value of expectedValues) {
  test(`${value} UI option serializes its API enum value`, () => {
    const payload = buildWeeklyBatchPayload(input(value as WeeklyBatchPayloadInput["transitionType"]));
    assert.equal(payload.transitionType, value);
    assert.equal(payload.transitionDurationSeconds, value === "NONE" ? null : 0.4);
    assert.ok(!payload.transitionType.includes(" "));
  });
}

test("Amy, word mode, center position, and Zoom In produce the exact API fields", () => {
  const payload = buildWeeklyBatchPayload(input("ZOOM_IN"));
  assert.deepEqual({
    defaultVoice: payload.defaultVoice,
    subtitleDisplayMode: payload.subtitleDisplayMode,
    subtitleFontFamily: payload.subtitleFontFamily,
    subtitlePosition: payload.subtitlePosition,
    transitionType: payload.transitionType,
    transitionDurationSeconds: payload.transitionDurationSeconds,
    narrationVolumePercent: payload.narrationVolumePercent,
    originalAudioVolumePercent: payload.originalAudioVolumePercent,
    muteOriginalAudio: payload.muteOriginalAudio,
  }, {
    defaultVoice: "piper:en_US-amy-medium",
    subtitleDisplayMode: "WORD_BY_WORD",
    subtitleFontFamily: "Segoe UI",
    subtitlePosition: "CENTER",
    transitionType: "ZOOM_IN",
    transitionDurationSeconds: 0.4,
    narrationVolumePercent: 100,
    originalAudioVolumePercent: 15,
    muteOriginalAudio: false,
  });
});
