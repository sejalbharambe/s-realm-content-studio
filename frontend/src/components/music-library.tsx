"use client";

import { useEffect, useRef, useState } from "react";

import { apiUrl, formatDuration, type MusicAsset } from "@/lib/content-studio-api";

type MusicLibraryProps = {
  tracks: MusicAsset[];
  selectedId?: number | null;
  onSelect?: (id: number) => void;
  onDelete?: (id: number) => void;
};

export function MusicLibrary({ tracks, selectedId, onSelect, onDelete }: MusicLibraryProps) {
  const audioRef = useRef<HTMLAudioElement | null>(null);
  const [playingId, setPlayingId] = useState<number | null>(null);

  useEffect(() => () => audioRef.current?.pause(), []);

  const togglePreview = async (track: MusicAsset) => {
    if (playingId === track.id && audioRef.current) {
      audioRef.current.pause();
      audioRef.current.currentTime = 0;
      audioRef.current = null;
      setPlayingId(null);
      return;
    }

    audioRef.current?.pause();
    const audio = new Audio(apiUrl(track.streamUrl));
    audio.onended = () => {
      audioRef.current = null;
      setPlayingId(null);
    };
    audio.onerror = () => {
      audioRef.current = null;
      setPlayingId(null);
    };
    audioRef.current = audio;
    setPlayingId(track.id);
    try {
      await audio.play();
    } catch {
      audioRef.current = null;
      setPlayingId(null);
    }
  };

  if (tracks.length === 0) {
    return (
      <div className="brand-surface rounded-[28px] px-5 py-8 text-sm text-[color:var(--muted)]">
        No music has been uploaded yet.
      </div>
    );
  }

  return (
    <div className="grid gap-4 md:grid-cols-2 xl:grid-cols-3">
      {tracks.map((track) => {
        const selected = selectedId === track.id;
        return (
          <article
            key={track.id}
            className={[
              "brand-surface rounded-[26px] p-5 transition",
              selected ? "border-[rgba(99,216,210,0.55)] shadow-[0_16px_36px_rgba(99,216,210,0.14)]" : "",
            ].join(" ")}
          >
            <div className="space-y-4">
              <div>
                <div className="flex flex-wrap items-center gap-2">
                  <h3 className="break-all font-semibold text-[color:var(--foreground)]">
                    {track.originalFilename}
                  </h3>
                  {selected ? <span className="brand-badge px-2 py-1 text-[10px]">Selected</span> : null}
                </div>
                <p className="mt-2 text-sm text-[color:var(--muted)]">
                  {formatDuration(track.durationSeconds)} · {track.format}
                </p>
              </div>
              <div className="flex flex-wrap gap-2">
                <button type="button" onClick={() => void togglePreview(track)} className="brand-secondary px-4 py-2 text-sm">
                  {playingId === track.id ? "Stop" : "Preview"}
                </button>
                {onSelect ? (
                  <button type="button" onClick={() => onSelect(track.id)} className="brand-cta px-4 py-2 text-sm text-white">
                    {selected ? "Selected" : "Select"}
                  </button>
                ) : null}
                {onDelete ? (
                  <button type="button" onClick={() => onDelete(track.id)} className="brand-secondary px-4 py-2 text-sm text-[#9d3f4b]">
                    Delete
                  </button>
                ) : null}
              </div>
            </div>
          </article>
        );
      })}
    </div>
  );
}
