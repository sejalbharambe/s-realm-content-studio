import type { TransitionType } from "./content-studio-api.ts";

export type TransitionOption = {
  value: TransitionType;
  label: string;
  description: string;
  timed: boolean;
};

export const TRANSITION_OPTIONS: readonly TransitionOption[] = [
  { value: "NONE", label: "None", description: "Clean cuts", timed: false },
  { value: "CROSSFADE", label: "Crossfade", description: "Soft blend", timed: true },
  { value: "FADE", label: "Fade", description: "Through black", timed: true },
  { value: "DISSOLVE", label: "Dissolve", description: "Textured blend", timed: true },
  { value: "WIPE_LEFT", label: "Wipe Left", description: "Reveal left", timed: true },
  { value: "WIPE_RIGHT", label: "Wipe Right", description: "Reveal right", timed: true },
  { value: "SLIDE_LEFT", label: "Slide Left", description: "Move left", timed: true },
  { value: "SLIDE_RIGHT", label: "Slide Right", description: "Move right", timed: true },
  { value: "ZOOM_IN", label: "Zoom In", description: "Push forward", timed: true },
  { value: "ZOOM_OUT", label: "Zoom Out", description: "Pull back", timed: true },
];

export function transitionName(value: TransitionType) {
  return TRANSITION_OPTIONS.find(item => item.value === value)?.label ?? value;
}
