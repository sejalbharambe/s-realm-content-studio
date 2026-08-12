import assert from "node:assert/strict";
import test from "node:test";

import {
  DEFAULT_TRANSITION_DURATION,
  TIMED_TRANSITIONS,
  buildTransitionSettingsRequest,
  initialTransitionDuration,
  runTransitionRenderWorkflow,
} from "./transition-settings.ts";

test("missing and invalid API durations initialize to 0.4", () => {
  assert.equal(initialTransitionDuration(null), DEFAULT_TRANSITION_DURATION);
  assert.equal(initialTransitionDuration(undefined), DEFAULT_TRANSITION_DURATION);
  assert.equal(initialTransitionDuration(Number.NaN), DEFAULT_TRANSITION_DURATION);
  assert.equal(initialTransitionDuration(0.4), 0.4);
});

for (const transitionType of TIMED_TRANSITIONS) {
  test(`${transitionType} serializes the default numeric duration`, () => {
    assert.deepEqual(buildTransitionSettingsRequest(transitionType, 0.4), {
      transitionType,
      transitionDurationSeconds: 0.4,
    });
  });
}

test("minimum and maximum timed durations are accepted", () => {
  assert.equal(buildTransitionSettingsRequest("WIPE_RIGHT", 0.2).transitionDurationSeconds, 0.2);
  assert.equal(buildTransitionSettingsRequest("ZOOM_OUT", 1.5).transitionDurationSeconds, 1.5);
});

test("invalid timed durations cannot produce a request", () => {
  assert.throws(() => buildTransitionSettingsRequest("WIPE_LEFT", Number.NaN));
  assert.throws(() => buildTransitionSettingsRequest("FADE", null as unknown as number));
  assert.throws(() => buildTransitionSettingsRequest("DISSOLVE", 0.19));
  assert.throws(() => buildTransitionSettingsRequest("SLIDE_RIGHT", 1.51));
  assert.throws(() => buildTransitionSettingsRequest("SLIDE_LEFT", 0.5, 0.45));
});

test("NONE is the only transition that serializes a null duration", () => {
  assert.deepEqual(buildTransitionSettingsRequest("NONE", 0.4), {
    transitionType: "NONE",
    transitionDurationSeconds: null,
  });
});

test("invalid transition settings stop before saves and render", async () => {
  const calls: string[] = [];
  await assert.rejects(() => runTransitionRenderWorkflow({
    transitionType: "WIPE_RIGHT",
    transitionDurationSeconds: Number.NaN,
    saveTransition: async () => { calls.push("transition"); },
    saveOtherSettings: async () => { calls.push("other"); },
    render: async () => { calls.push("render"); return 1; },
  }));
  assert.deepEqual(calls, []);
});

test("valid generation saves transition, then other settings, then renders", async () => {
  const calls: string[] = [];
  const result = await runTransitionRenderWorkflow({
    transitionType: "WIPE_RIGHT",
    transitionDurationSeconds: 0.4,
    saveTransition: async request => { calls.push(`transition:${request.transitionDurationSeconds}`); },
    saveOtherSettings: async () => { calls.push("other"); },
    render: async () => { calls.push("render"); return 42; },
  });
  assert.equal(result, 42);
  assert.deepEqual(calls, ["transition:0.4", "other", "render"]);
});
