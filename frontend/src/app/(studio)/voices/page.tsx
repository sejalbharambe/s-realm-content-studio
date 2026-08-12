"use client";

import { useEffect, useState } from "react";

import { VoiceLibrary } from "@/components/voice-library";
import { apiUrl, readErrorMessage, type TtsVoice } from "@/lib/content-studio-api";

export default function VoicesPage() {
  const [voices, setVoices] = useState<TtsVoice[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    let active = true;

    const loadVoices = async () => {
      setLoading(true);
      setError(null);

      try {
        const response = await fetch(apiUrl("/api/tts/voices"), { cache: "no-store" });
        if (!response.ok) {
          throw new Error(await readErrorMessage(response));
        }

        const loadedVoices = (await response.json()) as TtsVoice[];
        if (active) {
          setVoices(loadedVoices);
        }
      } catch (fetchError) {
        if (active) {
          setError(fetchError instanceof Error ? fetchError.message : "Unable to load voices");
        }
      } finally {
        if (active) {
          setLoading(false);
        }
      }
    };

    void loadVoices();

    return () => {
      active = false;
    };
  }, []);

  return (
    <div className="space-y-8">
      <section className="space-y-2">
        <p className="brand-kicker text-xs">Voices</p>
        <h1 className="text-3xl font-semibold tracking-tight text-[color:var(--foreground)] md:text-4xl">
          Find the right voice for your content.
        </h1>
      </section>

      {error ? (
        <div className="rounded-[22px] border border-[rgba(255,138,120,0.18)] bg-[rgba(255,138,120,0.1)] px-4 py-3 text-sm text-[#9d3f4b]">
          {error}
        </div>
      ) : null}

      {loading ? (
        <section className="brand-surface rounded-[32px] px-6 py-8 text-sm text-[color:var(--muted)]">
          Loading voices...
        </section>
      ) : (
        <VoiceLibrary
          voices={voices}
          showFilters
          emptyTitle="No voices are available."
          emptyDescription="The backend did not return any Piper, local, or ElevenLabs voices."
        />
      )}
    </div>
  );
}
