"use client";

import { useEffect, useMemo, useRef, useState } from "react";

import { apiUrl, type TtsVoice } from "@/lib/content-studio-api";

export type VoicePreviewStatus = "idle" | "loading" | "playing" | "paused";
export type VoiceFilter = "all" | string;

type VoiceLibraryProps = {
  voices: TtsVoice[];
  selectedVoiceId?: string | null;
  onSelectVoice?: (voiceId: string) => void;
  className?: string;
  showFilters?: boolean;
  emptyTitle?: string;
  emptyDescription?: string;
};

function formatProviderGroup(provider: string) {
  switch (provider) {
    case "PIPER":
      return "Piper Voices";
    case "LOCAL":
      return "Local Voices";
    case "ELEVENLABS":
      return "ElevenLabs";
    default:
      return provider;
  }
}

function providerBadgeLabel(provider: string) {
  return provider.toUpperCase();
}

function providerFilterLabel(provider: string) {
  switch (provider) {
    case "PIPER":
      return "Piper";
    case "LOCAL":
      return "Local";
    case "ELEVENLABS":
      return "ElevenLabs";
    default:
      return provider;
  }
}

function providerOrder(provider: string) {
  if (provider === "PIPER") {
    return 0;
  }
  if (provider === "LOCAL") {
    return 1;
  }
  if (provider === "ELEVENLABS") {
    return 2;
  }
  return 3;
}

export function VoiceLibrary({
  voices,
  selectedVoiceId,
  onSelectVoice,
  className,
  showFilters = true,
  emptyTitle = "No voices available.",
  emptyDescription = "Voice previews will appear here once the backend returns available providers.",
}: VoiceLibraryProps) {
  const [filter, setFilter] = useState<VoiceFilter>("all");
  const [previewVoiceId, setPreviewVoiceId] = useState<string | null>(null);
  const [previewStatus, setPreviewStatus] = useState<VoicePreviewStatus>("idle");
  const [previewError, setPreviewError] = useState<string | null>(null);
  const audioRef = useRef<HTMLAudioElement | null>(null);
  const requestIdRef = useRef(0);

  const providers = useMemo(
    () => Array.from(new Set(voices.map((voice) => voice.provider))).sort((left, right) => {
      return providerOrder(left) - providerOrder(right) || left.localeCompare(right);
    }),
    [voices],
  );

  const filteredVoices = useMemo(() => {
    if (filter === "all") {
      return voices;
    }

    return voices.filter((voice) => voice.provider === filter);
  }, [filter, voices]);

  const groupedVoices = useMemo(() => {
    const groups = new Map<string, TtsVoice[]>();

    for (const voice of filteredVoices) {
      const current = groups.get(voice.provider) ?? [];
      current.push(voice);
      groups.set(voice.provider, current);
    }

    return Array.from(groups.entries())
      .sort(([left], [right]) => providerOrder(left) - providerOrder(right) || left.localeCompare(right))
      .map(([provider, items]) => ({ provider, items }));
  }, [filteredVoices]);

  useEffect(() => {
    return () => {
      const audio = audioRef.current;
      if (audio) {
        audio.pause();
        audio.src = "";
        audio.load();
      }
    };
  }, []);

  const resetPreview = () => {
    requestIdRef.current += 1;

    const audio = audioRef.current;
    if (audio) {
      audio.pause();
      audio.currentTime = 0;
      audio.src = "";
      audio.load();
    }

    audioRef.current = null;
    setPreviewVoiceId(null);
    setPreviewStatus("idle");
  };

  const handlePreview = async (voiceId: string) => {
    setPreviewError(null);
    const voice = voices.find((item) => item.id === voiceId);

    if (voice?.previewAvailable === false) {
      setPreviewError("Preview is not available for this voice.");
      return;
    }

    if (previewVoiceId === voiceId) {
      if (previewStatus === "playing" || previewStatus === "loading") {
        resetPreview();
        return;
      }

      if (previewStatus === "paused" && audioRef.current) {
        const audio = audioRef.current;
        const requestId = requestIdRef.current;
        setPreviewStatus("loading");

        try {
          await audio.play();
          if (requestIdRef.current === requestId) {
            setPreviewStatus("playing");
          }
        } catch {
          if (requestIdRef.current === requestId) {
            setPreviewError("Unable to preview this voice.");
            resetPreview();
          }
        }
        return;
      }
    }

    resetPreview();

    const requestId = requestIdRef.current + 1;
    requestIdRef.current = requestId;

    const audio = new Audio(apiUrl(`/api/tts/voices/${encodeURIComponent(voiceId)}/preview`));
    audio.preload = "auto";
    audioRef.current = audio;
    setPreviewVoiceId(voiceId);
    setPreviewStatus("loading");

    const handleEnded = () => {
      if (requestIdRef.current !== requestId) {
        return;
      }

      audioRef.current = null;
      setPreviewVoiceId(null);
      setPreviewStatus("idle");
    };

    const handlePause = () => {
      if (requestIdRef.current !== requestId || audio.ended) {
        return;
      }

      setPreviewStatus("paused");
    };

    const handleError = () => {
      if (requestIdRef.current !== requestId) {
        return;
      }

      audioRef.current = null;
      setPreviewVoiceId(null);
      setPreviewStatus("idle");
      setPreviewError("Unable to preview this voice.");
    };

    audio.addEventListener("ended", handleEnded);
    audio.addEventListener("pause", handlePause);
    audio.addEventListener("error", handleError);

    try {
      await audio.play();
      if (requestIdRef.current === requestId) {
        setPreviewStatus("playing");
      }
    } catch {
      if (requestIdRef.current === requestId) {
        setPreviewError("Unable to preview this voice.");
        resetPreview();
      }
    }
  };

  const getPreviewLabel = (voiceId: string) => {
    if (previewVoiceId !== voiceId) {
      return "Preview";
    }

    if (previewStatus === "loading") {
      return "Loading...";
    }

    if (previewStatus === "playing") {
      return "Stop";
    }

    if (previewStatus === "paused") {
      return "Resume";
    }

    return "Preview";
  };

  if (voices.length === 0) {
    return (
      <section className={["space-y-5", className ?? ""].join(" ")}>
        <div className="brand-surface rounded-[30px] px-6 py-8 text-sm text-[color:var(--muted)]">
          {emptyTitle}
          {emptyDescription ? <p className="mt-2 leading-6">{emptyDescription}</p> : null}
        </div>
      </section>
    );
  }

  return (
    <section className={["space-y-5", className ?? ""].join(" ")}>
      {showFilters ? (
        <div className="flex flex-wrap items-center gap-2">
          {[
            { value: "all", label: "All" },
            ...providers.map((provider) => ({ value: provider, label: providerFilterLabel(provider) })),
          ].map((item) => {
            const active = filter === item.value;
            return (
              <button
                key={item.value}
                type="button"
                onClick={() => setFilter(item.value)}
                className={[
                  "brand-chip px-4 py-2 text-xs font-medium transition",
                  active
                    ? "brand-chip-active text-[color:var(--foreground)] shadow-[0_10px_24px_rgba(255,138,120,0.14)]"
                    : "text-[color:var(--muted)] hover:text-[color:var(--foreground)]",
                ].join(" ")}
              >
                {item.label}
              </button>
            );
          })}
        </div>
      ) : null}

      {previewError ? (
        <div className="rounded-[20px] border border-[rgba(255,138,120,0.18)] bg-[rgba(255,138,120,0.1)] px-4 py-3 text-sm text-[#9d3f4b]">
          {previewError}
        </div>
      ) : null}

      {groupedVoices.length === 0 ? (
        <div className="brand-surface rounded-[30px] px-6 py-8 text-sm text-[color:var(--muted)]">
          No voices match the selected filter.
        </div>
      ) : (
        groupedVoices.map((group) => (
          <section key={group.provider} className="space-y-3">
            <div className="flex items-center justify-between gap-3">
              <h2 className="text-sm font-semibold uppercase tracking-[0.28em] text-[color:var(--muted)]">
                {formatProviderGroup(group.provider)}
              </h2>
              <span className="brand-badge px-3 py-1 text-[10px] font-medium">
                {providerBadgeLabel(group.provider)}
              </span>
            </div>

            <div className="grid gap-4 md:grid-cols-2 xl:grid-cols-3">
              {group.items.map((voice) => {
                const isSelected = selectedVoiceId === voice.id;

                return (
                  <article
                    key={voice.id}
                    className={[
                      "brand-surface rounded-[28px] p-5 transition",
                      isSelected
                        ? "border-[rgba(255,138,120,0.34)] shadow-[0_18px_40px_rgba(255,138,120,0.12)]"
                        : "hover:-translate-y-0.5",
                    ].join(" ")}
                  >
                    <div className="space-y-4">
                      <div className="flex items-start justify-between gap-3">
                        <div className="space-y-2">
                          <div className="flex flex-wrap items-center gap-2">
                            <h3 className="text-lg font-semibold text-[color:var(--foreground)]">
                              {voice.displayName}
                            </h3>
                            {isSelected ? (
                              <span className="brand-badge bg-[rgba(99,216,210,0.16)] px-2.5 py-1 text-[10px] font-medium text-[#2d7f7a]">
                                Selected
                              </span>
                            ) : null}
                          </div>

                          <div className="flex flex-wrap gap-2 text-[11px]">
                            <span className="brand-badge px-2.5 py-1 font-medium">
                              {providerBadgeLabel(voice.provider)}
                            </span>
                            {voice.language ? (
                              <span className="brand-badge px-2.5 py-1 font-medium normal-case tracking-normal">
                                {voice.language}
                              </span>
                            ) : null}
                            {voice.gender ? (
                              <span className="brand-badge px-2.5 py-1 font-medium normal-case tracking-normal">
                                {voice.gender}
                              </span>
                            ) : null}
                            {voice.quality ? (
                              <span className="brand-badge px-2.5 py-1 font-medium normal-case tracking-normal">
                                {voice.quality} quality
                              </span>
                            ) : null}
                          </div>
                        </div>
                      </div>

                      <div className="flex flex-wrap items-center gap-3">
                        <button
                          type="button"
                          disabled={voice.previewAvailable === false}
                          onClick={() => void handlePreview(voice.id)}
                          className="brand-secondary px-4 py-2 text-sm font-medium disabled:cursor-not-allowed disabled:opacity-50"
                        >
                          {voice.previewAvailable === false ? "Unavailable" : getPreviewLabel(voice.id)}
                        </button>

                        {onSelectVoice ? (
                          <button
                            type="button"
                            onClick={() => onSelectVoice(voice.id)}
                            className={[
                              "rounded-full px-4 py-2 text-sm font-medium transition",
                              isSelected
                                ? "brand-cta text-white"
                                : "brand-secondary hover:bg-[rgba(99,216,210,0.14)]",
                            ].join(" ")}
                          >
                            {isSelected ? "Selected" : "Select"}
                          </button>
                        ) : null}
                      </div>
                    </div>
                  </article>
                );
              })}
            </div>
          </section>
        ))
      )}
    </section>
  );
}
