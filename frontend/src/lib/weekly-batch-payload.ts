import type { SubtitleDisplayMode, SubtitlePosition, TransitionType } from "./content-studio-api.ts";
import { buildTransitionSettingsRequest } from "./transition-settings.ts";

export type WeeklyBatchPayloadInput = {
  name: string; weekStartDate: string; defaultVoice: string;
  stories: Array<{ text: string; voiceOverride: string | null }>;
  subtitleDisplayMode: SubtitleDisplayMode; subtitleFontFamily: string; subtitleFontSize: number;
  subtitleTextColor: string; subtitleOutlineColor: string; subtitleOutlineWidth: number;
  subtitlePosition: SubtitlePosition; subtitleBold: boolean; subtitleBackgroundEnabled: boolean;
  subtitleBackgroundColor: string; subtitleBackgroundOpacity: number;
  transitionType: TransitionType; transitionDurationSeconds: number;
  narrationVolumePercent: number; originalAudioVolumePercent: number; muteOriginalAudio: boolean;
};

export function buildWeeklyBatchPayload(input: WeeklyBatchPayloadInput) {
  const transition = buildTransitionSettingsRequest(
    input.transitionType,
    input.transitionDurationSeconds,
  );
  return {
    ...input,
    transitionType: transition.transitionType,
    transitionDurationSeconds: transition.transitionDurationSeconds,
  };
}
