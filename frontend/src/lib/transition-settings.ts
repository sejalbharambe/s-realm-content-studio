import type { TransitionType } from "@/lib/content-studio-api";
import { TRANSITION_OPTIONS } from "./transition-catalog.ts";

export const DEFAULT_TRANSITION_DURATION = 0.4;
export const MIN_TRANSITION_DURATION = 0.2;
export const MAX_TRANSITION_DURATION = 1.5;

export const TIMED_TRANSITIONS: readonly TransitionType[] =
  TRANSITION_OPTIONS.filter(option => option.timed).map(option => option.value);

export type TransitionSettingsRequest = {
  transitionType: TransitionType;
  transitionDurationSeconds: number | null;
};

export function initialTransitionDuration(value: number | null | undefined) {
  return typeof value === "number" && Number.isFinite(value) &&
    value >= MIN_TRANSITION_DURATION && value <= MAX_TRANSITION_DURATION
    ? value
    : DEFAULT_TRANSITION_DURATION;
}

export function isTimedTransition(value: TransitionType) {
  return value !== "NONE";
}

export function buildTransitionSettingsRequest(
  transitionType: TransitionType,
  transitionDurationSeconds: number,
  clipSafeMaximum = MAX_TRANSITION_DURATION,
): TransitionSettingsRequest {
  if (!isTimedTransition(transitionType)) {
    return { transitionType, transitionDurationSeconds: null };
  }

  const maximum = Math.min(MAX_TRANSITION_DURATION, clipSafeMaximum);
  if (!Number.isFinite(transitionDurationSeconds)) {
    throw new Error("Transition duration must be a number between 0.2 and 1.5 seconds.");
  }
  if (transitionDurationSeconds < MIN_TRANSITION_DURATION) {
    throw new Error("Transition duration must be at least 0.2 seconds.");
  }
  if (transitionDurationSeconds > maximum) {
    const label = maximum < MAX_TRANSITION_DURATION
      ? `${maximum.toFixed(2)} seconds for the shortest selected clip`
      : "1.5 seconds";
    throw new Error(`Transition duration must not exceed ${label}.`);
  }
  return { transitionType, transitionDurationSeconds };
}

type RenderWorkflowOptions<T> = {
  transitionType: TransitionType;
  transitionDurationSeconds: number;
  clipSafeMaximum?: number;
  onValidated?: () => void;
  saveTransition: (request: TransitionSettingsRequest) => Promise<void>;
  saveOtherSettings: () => Promise<unknown>;
  render: () => Promise<T>;
};

export async function runTransitionRenderWorkflow<T>(options: RenderWorkflowOptions<T>) {
  const request = buildTransitionSettingsRequest(
    options.transitionType,
    options.transitionDurationSeconds,
    options.clipSafeMaximum,
  );
  options.onValidated?.();
  await options.saveTransition(request);
  await options.saveOtherSettings();
  return options.render();
}
