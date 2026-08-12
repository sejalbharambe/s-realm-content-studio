"use client";

import { useParams, useRouter } from "next/navigation";
import { useEffect, useMemo, useState } from "react";

import { WorkflowStepper } from "@/components/workflow-stepper";
import { VoiceLibrary } from "@/components/voice-library";
import {
  apiUrl,
  formatDuration,
  readErrorMessage,
  type NarrationAudio,
  type TtsVoice,
  type VideoProject,
  type VoiceGenerationResult,
} from "@/lib/content-studio-api";

const STEP_LABELS = ["Story", "Voice", "Backgrounds", "Subtitles", "Review", "Render"];

export default function VoiceStepPage() {
  const router = useRouter();
  const params = useParams<{ projectId: string }>();
  const projectId = Number(params.projectId);
  const [project, setProject] = useState<VideoProject | null>(null);
  const [voices, setVoices] = useState<TtsVoice[]>([]);
  const [selectedVoice, setSelectedVoice] = useState<string>("");
  const [message, setMessage] = useState<string | null>(null);
  const [isGenerating, setIsGenerating] = useState(false);
  const [isLoadingVoices, setIsLoadingVoices] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [narrationAudio, setNarrationAudio] = useState<NarrationAudio | null>(null);

  useEffect(() => {
    const loadProjectAndVoices = async () => {
      setIsLoadingVoices(true);
      setError(null);

      try {
        const [projectResponse, voicesResponse] = await Promise.all([
          fetch(apiUrl(`/api/projects/${projectId}`), { cache: "no-store" }),
          fetch(apiUrl("/api/tts/voices"), { cache: "no-store" }),
        ]);

        if (!projectResponse.ok) {
          throw new Error(await readErrorMessage(projectResponse));
        }

        if (!voicesResponse.ok) {
          throw new Error(await readErrorMessage(voicesResponse));
        }

        const loadedProject = (await projectResponse.json()) as VideoProject;
        const loadedVoices = (await voicesResponse.json()) as TtsVoice[];
        setProject(loadedProject);
        setVoices(loadedVoices);
        setNarrationAudio(loadedProject.narrationAudio ?? null);
        setSelectedVoice(
          loadedProject.narrationAudio?.selectedVoice ?? loadedVoices[0]?.id ?? "",
        );
      } catch (fetchError) {
        const errorMessage =
          fetchError instanceof Error ? fetchError.message : "Unable to load project";
        setError(errorMessage);
      } finally {
        setIsLoadingVoices(false);
      }
    };

    if (Number.isFinite(projectId)) {
      void loadProjectAndVoices();
    }
  }, [projectId]);

  const selectedVoiceLabel = useMemo(
    () => voices.find((voice) => voice.id === selectedVoice)?.displayName ?? selectedVoice,
    [selectedVoice, voices],
  );

  const selectedVoiceDetails = useMemo(
    () => voices.find((voice) => voice.id === selectedVoice) ?? null,
    [selectedVoice, voices],
  );

  const handleGenerateVoice = async () => {
    setIsGenerating(true);
    setError(null);
    setMessage(null);

    try {
      const response = await fetch(apiUrl(`/api/projects/${projectId}/voice`), {
        method: "POST",
        headers: {
          "Content-Type": "application/json",
        },
        body: JSON.stringify({ selectedVoice }),
      });

      if (!response.ok) {
        throw new Error(await readErrorMessage(response));
      }

      const result = (await response.json()) as VoiceGenerationResult;
      setMessage(result.message);
      setNarrationAudio(result.narrationAudio);
      if (result.narrationAudio) {
        setSelectedVoice(result.narrationAudio.selectedVoice ?? selectedVoice);
        setProject((current) =>
          current
            ? {
                ...current,
                narrationAudio: result.narrationAudio,
                status: "VOICE_READY",
              }
            : current,
        );
      }
    } catch (generationError) {
      const generationMessage =
        generationError instanceof Error ? generationError.message : "Unable to generate voice";
      setError(generationMessage);
    } finally {
      setIsGenerating(false);
    }
  };

  const canContinue = Boolean(narrationAudio);
  const canGenerate = Boolean(project && selectedVoice && !isGenerating && !isLoadingVoices);

  return (
    <div className="mx-auto flex max-w-6xl flex-col gap-6">
      <section className="space-y-4">
        <div className="space-y-2">
          <p className="brand-kicker text-xs">Generate YouTube Video</p>
          <WorkflowStepper activeStep={2} labels={STEP_LABELS} />
          {project ? <p className="text-sm text-[color:var(--muted)]">{project.projectName}</p> : null}
        </div>
      </section>

      <section className="brand-surface rounded-[32px] px-6 py-6 md:px-8 md:py-8">
        <div className="space-y-5">
          {error ? (
            <div className="rounded-[22px] border border-[rgba(255,138,120,0.18)] bg-[rgba(255,138,120,0.1)] px-4 py-3 text-sm text-[#9d3f4b]">
              {error}
            </div>
          ) : null}

          {message ? (
            <div className="rounded-[22px] border border-[rgba(156,229,203,0.3)] bg-[rgba(156,229,203,0.16)] px-4 py-3 text-sm text-[#2d7f7a]">
              {message}
            </div>
          ) : null}

          <div className="space-y-2">
            <label className="text-xs uppercase tracking-[0.28em] text-[color:var(--muted)]">
              Voice selector
            </label>
            <VoiceLibrary
              voices={voices}
              selectedVoiceId={selectedVoice}
              onSelectVoice={setSelectedVoice}
              emptyTitle={isLoadingVoices ? "Loading voices..." : "No voices are available."}
              emptyDescription={
                isLoadingVoices
                  ? "Fetching the available Piper, local, and ElevenLabs voices."
                  : "The backend did not return any voices."
              }
            />
          </div>

          {selectedVoiceDetails ? (
            <div className="brand-panel-soft rounded-[20px] px-4 py-3 text-sm text-[color:var(--muted)]">
              Selected voice: {selectedVoiceDetails.displayName}
            </div>
          ) : null}

          {narrationAudio ? (
            <div className="space-y-4 rounded-[24px] border border-[rgba(116,132,170,0.14)] bg-[rgba(255,255,255,0.88)] p-5 shadow-[0_12px_34px_rgba(67,74,110,0.08)]">
              <div className="space-y-1">
                <p className="text-sm font-semibold text-[color:var(--foreground)]">Narration ready</p>
                <p className="text-sm text-[color:var(--muted)]">
                  {selectedVoiceLabel} - {formatDuration(narrationAudio.durationSeconds)}
                </p>
              </div>
              <audio
                controls
                preload="metadata"
                className="w-full"
                src={apiUrl(narrationAudio.audioUrl)}
              />
              <div className="flex flex-wrap items-center gap-3">
                <button
                  type="button"
                  onClick={() => void handleGenerateVoice()}
                  disabled={!canGenerate}
                  className="brand-secondary px-5 py-3 text-sm font-medium"
                >
                  {isGenerating ? "Regenerating..." : "Regenerate Voice"}
                </button>
                <button
                  type="button"
                  onClick={() => router.push(`/create/youtube/${projectId}/backgrounds`)}
                  disabled={!canContinue}
                  className="brand-cta px-5 py-3 text-sm font-medium text-white disabled:opacity-50"
                >
                  Continue
                </button>
              </div>
            </div>
          ) : (
            <div className="flex flex-wrap items-center gap-3">
              <button
                type="button"
                onClick={() => void handleGenerateVoice()}
                disabled={!canGenerate}
                className="brand-cta px-5 py-3 text-sm font-medium text-white disabled:opacity-50"
              >
                {isLoadingVoices ? "Loading voices..." : isGenerating ? "Generating..." : "Generate Voice"}
              </button>
            </div>
          )}
        </div>
      </section>
    </div>
  );
}
