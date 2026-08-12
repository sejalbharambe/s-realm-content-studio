export type VideoAsset = {
  id: number;
  originalFilename: string;
  storedFilename: string;
  fileType: string;
  fileSize: number;
  durationSeconds: number | null;
  width: number | null;
  height: number | null;
  createdAt: string;
  previewUrl: string;
};

export type VideoProjectBackground = {
  id: number;
  projectId: number;
  videoAssetId: number;
  sequenceOrder: number;
  startOffsetSeconds: number;
  durationSeconds: number;
  createdAt: string;
  videoAsset: VideoAsset;
};

export type ProjectBackgrounds = {
  projectId: number;
  narrationDurationSeconds: number;
  targetDurationSeconds: number;
  totalDurationSeconds: number;
  usableDurationSeconds: number;
  backgrounds: VideoProjectBackground[];
};

export type UploadState = {
  id: string;
  name: string;
  progress: number;
  status: "queued" | "uploading" | "success" | "error";
  error?: string;
};

export type ApiError = {
  message?: string;
  error?: string;
  code?: string;
};

export type VideoProject = {
  id: number;
  projectName: string;
  storyText: string;
  status: "DRAFT" | "VOICE_PENDING" | "VOICE_READY" | "VIDEO_READY" | "COMPLETED" | "FAILED";
  transitionType: TransitionType | null;
  transitionDurationSeconds: number | null;
  createdAt: string;
  updatedAt: string;
  narrationAudio?: NarrationAudio | null;
  music: ProjectMusicSettings;
  audio: ProjectAudioSettings;
  subtitleStyle: SubtitleStyleSettings;
};

export type SubtitlePosition = "BOTTOM" | "CENTER" | "TOP";
export type SubtitleDisplayMode = "SENTENCE" | "WORD_BY_WORD";

export type SubtitleStyleSettings = {
  projectId: number;
  fontFamily: string;
  fontSize: number;
  textColor: string;
  outlineColor: string;
  outlineWidth: number;
  position: SubtitlePosition;
  bold: boolean;
  backgroundEnabled: boolean;
  backgroundColor: string;
  backgroundOpacity: number;
  displayMode: SubtitleDisplayMode;
};

export type SubtitleFont = { name: string; available: boolean };

export type TransitionType =
  | "NONE"
  | "CROSSFADE"
  | "FADE"
  | "DISSOLVE"
  | "WIPE_LEFT"
  | "WIPE_RIGHT"
  | "SLIDE_LEFT"
  | "SLIDE_RIGHT"
  | "ZOOM_IN"
  | "ZOOM_OUT";

export type ProjectAudioSettings = {
  projectId: number;
  narrationVolumePercent: number;
  originalVideoAudioVolumePercent: number;
  muteOriginalVideoAudio: boolean;
};

export type MusicAsset = {
  id: number;
  originalFilename: string;
  storedFilename: string;
  fileType: string;
  format: string;
  fileSize: number;
  durationSeconds: number;
  createdAt: string;
  streamUrl: string;
};

export type ProjectMusicSettings = {
  projectId: number;
  musicAsset: MusicAsset | null;
  volumePercent: number;
};

export type BrandSettings = {
  id: number;
  updatedAt: string;
  outroAsset: VideoAsset | null;
};

export type SubtitleSegment = {
  id: number;
  projectId: number;
  sequenceOrder: number;
  text: string;
  startTimeSeconds: number;
  endTimeSeconds: number;
  createdAt: string;
};

export type ProjectSubtitles = {
  projectId: number;
  narrationDurationSeconds: number;
  totalDurationSeconds: number;
  subtitles: SubtitleSegment[];
};

export type SubtitleSegmentUpdate = {
  id: number;
  text: string;
};

export type GeneratedVideoStatus = "RENDERING" | "COMPLETED" | "FAILED";

export type GeneratedVideo = {
  id: number;
  projectId: number;
  fileName: string;
  durationSeconds: number | null;
  width: number | null;
  height: number | null;
  fileSize: number | null;
  status: GeneratedVideoStatus;
  createdAt: string;
  streamUrl: string;
  downloadUrl: string;
  appliedAudio: ProjectAudioSettings;
};

export type WeeklyBatchStatus = "DRAFT" | "READY" | "PROCESSING" | "COMPLETED" | "PARTIAL" | "FAILED" | "CANCELLED";
export type WeeklyBatchItemStatus = "QUEUED" | "GENERATING_VOICE" | "PREPARING_BACKGROUNDS" | "GENERATING_SUBTITLES" | "RENDERING" | "COMPLETED" | "FAILED" | "CANCELLED";
export type WeeklyBatchItem = {
  id: number; projectId: number; projectName: string; storyText: string;
  sequenceOrder: number; productionDay: number; dailySlot: number;
  voiceOverride: string | null; selectedVoice: string; status: WeeklyBatchItemStatus;
  failureReason: string | null; generatedVideoId: number | null;
};
export type WeeklyBatch = {
  id: number; name: string; weekStartDate: string; status: WeeklyBatchStatus;
  totalProjects: number; completedProjects: number; failedProjects: number;
  cancelledProjects: number; processingProjects: number; queuedProjects: number;
  defaultVoice: string; subtitleDisplayMode: SubtitleDisplayMode;
  transitionType: TransitionType; transitionDurationSeconds: number;
  narrationVolumePercent: number; originalAudioVolumePercent: number; muteOriginalAudio: boolean;
  createdAt: string; startedAt: string | null; completedAt: string | null; items: WeeklyBatchItem[];
};

export type YoutubeConnection = {
  connected: boolean; configured: boolean; channelName: string | null;
  channelId: string | null; connectedAt: string | null; uploadScopeGranted: boolean; reconnectRequired: boolean; publishingEnabled: boolean;
};
export type YoutubePublishingSettings = {
  timezone: string; morningStart: string; morningEnd: string;
  afternoonStart: string; afternoonEnd: string; eveningStart: string; eveningEnd: string;
  defaultCategoryId: string; defaultLanguage: string; defaultMadeForKids: boolean; brandName: string | null; descriptionFooter: string | null;
};
export type YoutubeMetadataQuality = {
  titleLength: number;
  titleLengthWithinTargetRange: boolean;
  descriptionPresent: boolean;
  hashtagsPresent: boolean;
  tagsPresent: boolean;
  duplicateTitleWarning: boolean;
  duplicateDescriptionWarning: boolean;
};
export type YoutubeMetadata = {
  id: number; generatedVideoId: number; projectId: number; batchItemId: number;
  title: string; description: string; hashtags: string[]; tags: string[];
  categoryId: string; language: string; madeForKids: boolean;
  status: "DRAFT" | "GENERATED" | "APPROVED" | "NEEDS_REVIEW";
  quality: YoutubeMetadataQuality | null; validationErrors: string[];
  createdAt: string; updatedAt: string;
};
export type YoutubeScheduleStatus = "DRAFT" | "READY" | "UPLOADING" | "UPLOADED" | "SCHEDULED" | "PUBLISHED" | "FAILED" | "NEEDS_RESCHEDULE" | "CANCELLED";
export type YoutubeScheduleEntry = {
  id: number; weeklyBatchId: number; batchItemId: number; generatedVideoId: number | null;
  productionDay: number; dailySlot: number; projectName: string; storyText: string; scheduledAt: string;
  scheduledLocalDateTime: string; timezone: string; status: YoutubeScheduleStatus;
  youtubeVideoId: string | null; failureReason: string | null; uploadStartedAt: string | null; uploadedAt: string | null;
  publishedAt: string | null; lastAttemptAt: string | null; uploadBytesUploaded: number | null; uploadTotalBytes: number | null;
  uploadSessionUri: string | null; metadata: YoutubeMetadata | null;
};

export type NarrationAudio = {
  id: number;
  projectId: number;
  durationSeconds: number;
  format: string;
  selectedVoice: string | null;
  createdAt: string;
  audioUrl: string;
};

export type TtsVoice = {
  id: string;
  displayName: string;
  gender: string | null;
  language: string | null;
  provider: string;
  quality: string | null;
  previewAvailable: boolean;
};

export type VoiceGenerationResult = {
  state: "DEVELOPMENT_STATE" | "READY";
  message: string | null;
  selectedVoice: string;
  narrationAudio: NarrationAudio | null;
};

const API_BASE_URL = process.env.NEXT_PUBLIC_API_BASE_URL ?? "http://localhost:8080";

export function apiUrl(path: string) {
  return `${API_BASE_URL}${path}`;
}

export function formatDuration(seconds: number | null) {
  if (seconds == null || Number.isNaN(seconds)) {
    return "Unknown";
  }

  const totalSeconds = Math.max(0, Math.round(seconds));
  const hours = Math.floor(totalSeconds / 3600);
  const minutes = Math.floor((totalSeconds % 3600) / 60);
  const remainingSeconds = totalSeconds % 60;

  if (hours > 0) {
    return `${hours}:${String(minutes).padStart(2, "0")}:${String(remainingSeconds).padStart(2, "0")}`;
  }

  return `${minutes}:${String(remainingSeconds).padStart(2, "0")}`;
}

export function formatDimensions(width: number | null, height: number | null) {
  if (!width || !height) {
    return "Unknown";
  }

  return `${width} x ${height}`;
}

export function formatBytes(bytes: number) {
  if (!Number.isFinite(bytes) || bytes < 0) {
    return "Unknown";
  }

  const units = ["B", "KB", "MB", "GB"];
  let value = bytes;
  let unitIndex = 0;

  while (value >= 1024 && unitIndex < units.length - 1) {
    value /= 1024;
    unitIndex += 1;
  }

  const precision = unitIndex === 0 ? 0 : 1;
  return `${value.toFixed(precision)} ${units[unitIndex]}`;
}

export function formatUploadDate(createdAt: string) {
  return new Intl.DateTimeFormat("en-US", {
    dateStyle: "medium",
    timeStyle: "short",
  }).format(new Date(createdAt));
}

export async function readErrorMessage(response: Response) {
  try {
    const error = (await response.json()) as ApiError;
    return error.message ?? error.error ?? "The request failed";
  } catch {
    return "The request failed";
  }
}
