"use client";

import { useCallback, useEffect, useMemo, useRef, useState } from "react";

import {
  apiUrl,
  formatDuration,
  type ProjectAudioSettings,
  type VideoProjectBackground,
} from "@/lib/content-studio-api";

type LiveAudioMixPreviewProps = {
  title: string;
  narrationUrl: string;
  narrationDurationSeconds: number;
  previewDurationSeconds?: number;
  backgrounds: VideoProjectBackground[];
  settings: ProjectAudioSettings;
  videoUrl?: string;
  audioOnly?: boolean;
};

type TimelineClip = VideoProjectBackground & { timelineStart: number; timelineEnd: number };

export function LiveAudioMixPreview({
  title,
  narrationUrl,
  narrationDurationSeconds,
  previewDurationSeconds,
  backgrounds,
  settings,
  videoUrl,
  audioOnly = false,
}: LiveAudioMixPreviewProps) {
  const timeline = useMemo<TimelineClip[]>(() => {
    let cursor = 0;
    return backgrounds.map((background) => {
      const clip = {
        ...background,
        timelineStart: cursor,
        timelineEnd: cursor + background.durationSeconds,
      };
      cursor = clip.timelineEnd;
      return clip;
    });
  }, [backgrounds]);

  const duration = Math.max(0, previewDurationSeconds ?? narrationDurationSeconds);
  const [currentTime, setCurrentTime] = useState(0);
  const [clipIndex, setClipIndex] = useState(0);
  const [playing, setPlaying] = useState(false);
  const [message, setMessage] = useState<string | null>(null);
  const visibleVideoRef = useRef<HTMLVideoElement>(null);
  const narrationRef = useRef<HTMLAudioElement>(null);
  const originalRef = useRef<HTMLAudioElement>(null);
  const contextRef = useRef<AudioContext | null>(null);
  const narrationGainRef = useRef<GainNode | null>(null);
  const originalGainRef = useRef<GainNode | null>(null);
  const graphReadyRef = useRef(false);
  const pendingTimeRef = useRef(0);
  const playingRef = useRef(false);

  const activeClip = timeline[clipIndex] ?? null;
  const hasGeneratedVisual = Boolean(videoUrl);
  const hasVisual = !audioOnly;

  const findClipIndex = useCallback(
    (time: number) => {
      const found = timeline.findIndex((clip) => time >= clip.timelineStart && time < clip.timelineEnd);
      return found >= 0 ? found : Math.max(0, timeline.length - 1);
    },
    [timeline],
  );

  const clipSourceTime = useCallback(
    (time: number, index: number) => {
      const clip = timeline[index];
      return clip ? clip.startOffsetSeconds + Math.max(0, time - clip.timelineStart) : 0;
    },
    [timeline],
  );

  const ensureAudioGraph = useCallback(async () => {
    if (!graphReadyRef.current) {
      const AudioContextClass = window.AudioContext;
      const context = new AudioContextClass();
      const narration = narrationRef.current;
      const original = originalRef.current;
      if (!narration || !original) return;

      const narrationGain = context.createGain();
      const originalGain = context.createGain();
      context.createMediaElementSource(narration).connect(narrationGain).connect(context.destination);
      context.createMediaElementSource(original).connect(originalGain).connect(context.destination);
      contextRef.current = context;
      narrationGainRef.current = narrationGain;
      originalGainRef.current = originalGain;
      narrationGain.gain.value = settings.narrationVolumePercent / 100;
      originalGain.gain.value = settings.muteOriginalVideoAudio
        ? 0
        : settings.originalVideoAudioVolumePercent / 100;
      graphReadyRef.current = true;
    }
    if (contextRef.current?.state === "suspended") {
      await contextRef.current.resume();
    }
  }, [settings]);

  useEffect(() => {
    narrationGainRef.current?.gain.setTargetAtTime(
      settings.narrationVolumePercent / 100,
      contextRef.current?.currentTime ?? 0,
      0.01,
    );
    originalGainRef.current?.gain.setTargetAtTime(
      settings.muteOriginalVideoAudio ? 0 : settings.originalVideoAudioVolumePercent / 100,
      contextRef.current?.currentTime ?? 0,
      0.01,
    );
  }, [settings]);

  const positionMedia = useCallback(
    (time: number, force = false) => {
      const bounded = Math.min(duration, Math.max(0, time));
      pendingTimeRef.current = bounded;
      const nextClipIndex = findClipIndex(bounded);
      if (nextClipIndex !== clipIndex) setClipIndex(nextClipIndex);

      const narration = narrationRef.current;
      if (narration && (force || Math.abs(narration.currentTime - bounded) > 0.25)) {
        narration.currentTime = bounded;
      }

      const sourceTime = clipSourceTime(bounded, nextClipIndex);
      const original = originalRef.current;
      if (original && nextClipIndex === clipIndex && (force || Math.abs(original.currentTime - sourceTime) > 0.25)) {
        original.currentTime = sourceTime;
      }

      if (hasVisual) {
        const visible = visibleVideoRef.current;
        const visualTime = hasGeneratedVisual ? bounded : sourceTime;
        if (visible && nextClipIndex === clipIndex && (force || Math.abs(visible.currentTime - visualTime) > 0.25)) {
          visible.currentTime = visualTime;
        }
      }
      setCurrentTime(bounded);
    },
    [clipIndex, clipSourceTime, duration, findClipIndex, hasGeneratedVisual, hasVisual],
  );

  const startSources = useCallback(async () => {
    await ensureAudioGraph();
    positionMedia(pendingTimeRef.current, true);
    const operations: Promise<unknown>[] = [];
    if (narrationRef.current && pendingTimeRef.current < narrationDurationSeconds) operations.push(narrationRef.current.play());
    if (originalRef.current && activeClip) operations.push(originalRef.current.play());
    if (hasVisual && visibleVideoRef.current) operations.push(visibleVideoRef.current.play());
    await Promise.allSettled(operations);
    playingRef.current = true;
    setPlaying(true);
    setMessage(null);
  }, [activeClip, ensureAudioGraph, hasVisual, narrationDurationSeconds, positionMedia]);

  const pauseSources = useCallback(() => {
    narrationRef.current?.pause();
    originalRef.current?.pause();
    visibleVideoRef.current?.pause();
    playingRef.current = false;
    setPlaying(false);
  }, []);

  const togglePlayback = async () => {
    if (playingRef.current) {
      pauseSources();
      return;
    }
    try {
      if (pendingTimeRef.current >= duration) positionMedia(0, true);
      await startSources();
    } catch {
      setMessage("Preview playback could not start. Check that the source media is available.");
      pauseSources();
    }
  };

  const updateFromMaster = () => {
    let nextTime = narrationRef.current?.currentTime ?? 0;
    if (hasVisual && visibleVideoRef.current) {
      nextTime = hasGeneratedVisual
        ? visibleVideoRef.current.currentTime
        : (activeClip?.timelineStart ?? 0) +
          Math.max(0, visibleVideoRef.current.currentTime - (activeClip?.startOffsetSeconds ?? 0));
      if (hasGeneratedVisual) {
        visibleVideoRef.current.muted = nextTime < narrationDurationSeconds;
      }
    }
    if (nextTime >= duration - 0.03) {
      positionMedia(duration, true);
      pauseSources();
      return;
    }
    const nextIndex = findClipIndex(nextTime);
    if (nextIndex !== clipIndex) {
      pendingTimeRef.current = nextTime;
      setClipIndex(nextIndex);
    }
    positionMedia(nextTime);
  };

  const handleLoaded = () => {
    const sourceTime = clipSourceTime(pendingTimeRef.current, clipIndex);
    if (originalRef.current) originalRef.current.currentTime = sourceTime;
    if (!hasGeneratedVisual && visibleVideoRef.current) visibleVideoRef.current.currentTime = sourceTime;
    if (playingRef.current) void startSources();
  };

  useEffect(() => () => {
    pauseSources();
    void contextRef.current?.close();
  }, [pauseSources]);

  if (!activeClip || !narrationUrl) {
    return (
      <section className="brand-panel-soft rounded-[26px] p-5 text-sm text-[color:var(--muted)]">
        {title} is unavailable until narration and at least one background are selected.
      </section>
    );
  }

  return (
    <section className="brand-panel-soft rounded-[26px] p-5">
      <div className="mb-4 flex flex-wrap items-center justify-between gap-3">
        <div>
          <p className="brand-kicker text-xs">{audioOnly ? "Audio Mix Preview" : "Video + Live Audio Preview"}</p>
          <h2 className="mt-1 text-lg font-semibold text-[color:var(--foreground)]">{title}</h2>
        </div>
        <span className="text-xs text-[color:var(--muted)]">
          Narration {settings.narrationVolumePercent}% · Original {settings.muteOriginalVideoAudio ? "Muted" : `${settings.originalVideoAudioVolumePercent}%`}
        </span>
      </div>

      {hasVisual ? (
        <video
          ref={visibleVideoRef}
          crossOrigin="anonymous"
          muted
          playsInline
          preload="metadata"
          src={hasGeneratedVisual ? apiUrl(videoUrl!) : apiUrl(activeClip.videoAsset.previewUrl)}
          onLoadedMetadata={handleLoaded}
          onTimeUpdate={updateFromMaster}
          className="aspect-video w-full rounded-[20px] bg-black object-contain"
        />
      ) : null}

      <audio ref={narrationRef} crossOrigin="anonymous" preload="metadata" src={apiUrl(narrationUrl)} onTimeUpdate={audioOnly ? updateFromMaster : undefined} />
      <audio ref={originalRef} crossOrigin="anonymous" preload="metadata" src={apiUrl(activeClip.videoAsset.previewUrl)} onLoadedMetadata={handleLoaded} />

      <div className="mt-4 flex items-center gap-3">
        <button type="button" onClick={() => void togglePlayback()} className="brand-secondary min-w-24 px-4 py-2 text-sm">
          {playing ? "Pause" : "Play"}
        </button>
        <span className="w-12 text-right text-xs text-[color:var(--muted)]">{formatDuration(currentTime)}</span>
        <input
          aria-label={`${title} seek`}
          type="range"
          min="0"
          max={duration || 1}
          step="0.05"
          value={currentTime}
          onChange={(event) => positionMedia(Number(event.target.value), true)}
          className="min-w-0 flex-1"
        />
        <span className="w-12 text-xs text-[color:var(--muted)]">{formatDuration(duration)}</span>
      </div>
      {message ? <p className="mt-3 text-sm text-rose-600">{message}</p> : null}
    </section>
  );
}
