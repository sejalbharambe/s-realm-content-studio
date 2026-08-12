"use client";

import { useParams, useRouter } from "next/navigation";
import { useCallback, useEffect, useMemo, useState } from "react";

import { WorkflowStepper } from "@/components/workflow-stepper";
import { SubtitleStyleEditor } from "@/components/subtitle-style-editor";
import {
  apiUrl,
  formatDuration,
  readErrorMessage,
  type ProjectSubtitles,
  type SubtitleSegment,
  type VideoProject,
} from "@/lib/content-studio-api";

const STEP_LABELS = ["Story", "Voice", "Backgrounds", "Subtitles", "Review", "Render"];

function formatSubtitleTime(seconds: number) {
  const totalSeconds = Math.max(0, Math.floor(seconds));
  const minutes = Math.floor(totalSeconds / 60);
  const remainingSeconds = totalSeconds % 60;
  return `${String(minutes).padStart(2, "0")}:${String(remainingSeconds).padStart(2, "0")}`;
}

export default function SubtitlesStepPage() {
  const params = useParams<{ projectId: string }>();
  const router = useRouter();
  const projectId = Number(params.projectId);

  const [project, setProject] = useState<VideoProject | null>(null);
  const [subtitles, setSubtitles] = useState<ProjectSubtitles | null>(null);
  const [draftSubtitles, setDraftSubtitles] = useState<SubtitleSegment[]>([]);
  const [loading, setLoading] = useState(true);
  const [generating, setGenerating] = useState(false);
  const [saving, setSaving] = useState(false);
  const [continuing, setContinuing] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const loadProject = useCallback(async () => {
    const response = await fetch(apiUrl(`/api/projects/${projectId}`), { cache: "no-store" });
    if (!response.ok) {
      throw new Error(await readErrorMessage(response));
    }
    return (await response.json()) as VideoProject;
  }, [projectId]);

  const loadSubtitles = useCallback(async () => {
    const response = await fetch(apiUrl(`/api/projects/${projectId}/subtitles`), {
      cache: "no-store",
    });
    if (!response.ok) {
      throw new Error(await readErrorMessage(response));
    }
    return (await response.json()) as ProjectSubtitles;
  }, [projectId]);

  const loadData = useCallback(async () => {
    setLoading(true);
    setError(null);

    try {
      const [loadedProject, loadedSubtitles] = await Promise.all([loadProject(), loadSubtitles()]);
      setProject(loadedProject);
      setSubtitles(loadedSubtitles);
      setDraftSubtitles(loadedSubtitles.subtitles);
    } catch (fetchError) {
      const message = fetchError instanceof Error ? fetchError.message : "Unable to load subtitles";
      setError(message);
    } finally {
      setLoading(false);
    }
  }, [loadProject, loadSubtitles]);

  useEffect(() => {
    if (Number.isFinite(projectId)) {
      void loadData();
      router.prefetch(`/create/youtube/${projectId}/review`);
    }
  }, [loadData, projectId, router]);

  const totalDuration = useMemo(
    () => draftSubtitles[draftSubtitles.length - 1]?.endTimeSeconds ?? 0,
    [draftSubtitles],
  );

  const subtitlesDirty = useMemo(() => {
    if (!subtitles || subtitles.subtitles.length !== draftSubtitles.length) {
      return false;
    }
    return draftSubtitles.some(
      (segment, index) => segment.text !== subtitles.subtitles[index]?.text,
    );
  }, [draftSubtitles, subtitles]);

  const handleRegenerate = async () => {
    setGenerating(true);
    setError(null);

    try {
      const response = await fetch(apiUrl(`/api/projects/${projectId}/subtitles/generate`), {
        method: "POST",
      });
      if (!response.ok) {
        throw new Error(await readErrorMessage(response));
      }

      const result = (await response.json()) as ProjectSubtitles;
      setSubtitles(result);
      setDraftSubtitles(result.subtitles);
    } catch (mutationError) {
      const message =
        mutationError instanceof Error ? mutationError.message : "Unable to generate subtitles";
      setError(message);
    } finally {
      setGenerating(false);
    }
  };

  const saveSubtitleEdits = async () => {
    if (draftSubtitles.length === 0) {
      return;
    }

    const response = await fetch(apiUrl(`/api/projects/${projectId}/subtitles`), {
      method: "PUT",
      headers: {
        "Content-Type": "application/json",
      },
      body: JSON.stringify({
        subtitles: draftSubtitles.map((segment) => ({
          id: segment.id,
          text: segment.text,
        })),
      }),
    });

    if (!response.ok) {
      throw new Error(await readErrorMessage(response));
    }

    const result = (await response.json()) as ProjectSubtitles;
    setSubtitles(result);
    setDraftSubtitles(result.subtitles);
  };

  const handleSave = async () => {
    setSaving(true);
    setError(null);
    try {
      await saveSubtitleEdits();
    } catch (mutationError) {
      setError(mutationError instanceof Error ? mutationError.message : "Unable to save subtitles");
    } finally {
      setSaving(false);
    }
  };

  const handleContinue = async () => {
    setContinuing(true);
    setError(null);
    try {
      if (subtitlesDirty) {
        await saveSubtitleEdits();
      }
      router.push(`/create/youtube/${projectId}/review`);
    } catch (mutationError) {
      setError(mutationError instanceof Error ? mutationError.message : "Unable to save subtitles");
      setContinuing(false);
    }
  };

  const canContinue = Boolean(project?.narrationAudio);

  return (
    <div className="mx-auto flex max-w-6xl flex-col gap-6">
      <section className="space-y-4">
        <div className="space-y-2">
          <p className="text-xs uppercase tracking-[0.34em] text-emerald-200/70">
            Generate YouTube Video
          </p>
          <WorkflowStepper activeStep={4} labels={STEP_LABELS} />
        </div>
      </section>

      <section className="rounded-[32px] border border-white/10 bg-white/5 px-6 py-6 shadow-[0_24px_80px_rgba(0,0,0,0.18)] backdrop-blur-xl md:px-8 md:py-8">
        <div className="flex flex-col gap-5">
          <div className="space-y-2">
            <p className="text-xs uppercase tracking-[0.34em] text-emerald-200/70">Subtitles</p>
            <h1 className="text-3xl font-semibold tracking-tight text-white md:text-4xl">
              Shape the narration captions
            </h1>
          </div>

          {error ? (
            <div className="rounded-[22px] border border-rose-500/20 bg-rose-500/10 px-4 py-3 text-sm text-rose-100">
              {error}
            </div>
          ) : null}

          <div className="grid gap-4 lg:grid-cols-[1.3fr_0.7fr]">
            <article className="rounded-[28px] border border-white/10 bg-[rgba(7,12,21,0.45)] p-5">
              <div className="space-y-3">
                <p className="text-xs uppercase tracking-[0.28em] text-slate-400">Project</p>
                <div className="space-y-1">
                  <h2 className="text-2xl font-semibold text-white">
                    {project?.projectName ?? "Loading project..."}
                  </h2>
                  <p className="text-sm leading-6 text-slate-300">
                    {project?.storyText ?? "Loading story information..."}
                  </p>
                </div>
              </div>
            </article>

            <article className="rounded-[28px] border border-white/10 bg-[rgba(7,12,21,0.45)] p-5">
              <div className="space-y-3">
                <p className="text-xs uppercase tracking-[0.28em] text-slate-400">Narration</p>
                <div className="space-y-1">
                  <p className="text-sm font-medium text-white">
                    {project?.narrationAudio
                      ? `Ready - ${formatDuration(project.narrationAudio.durationSeconds)}`
                      : "Not generated yet"}
                  </p>
                  <p className="text-sm text-slate-400">Current workflow step: Subtitles</p>
                </div>
              </div>
            </article>
          </div>
        </div>
      </section>

      <section className="rounded-[32px] border border-white/10 bg-white/5 px-6 py-6 shadow-[0_24px_80px_rgba(0,0,0,0.18)] backdrop-blur-xl md:px-8 md:py-8">
        <div className="flex flex-col gap-5">
          <div className="flex flex-wrap items-center justify-between gap-3">
            <div className="space-y-1">
              <p className="text-xs uppercase tracking-[0.28em] text-slate-400">Subtitle controls</p>
              <h2 className="text-xl font-semibold text-white">Minimal caption editing</h2>
            </div>

          </div>

          <div className="flex flex-wrap gap-3">
            <button
              type="button"
              onClick={() => router.push(`/create/youtube/${projectId}/backgrounds`)}
              className="rounded-full border border-white/10 px-5 py-3 text-sm font-medium text-white transition hover:bg-white/6"
            >
              Back to Backgrounds
            </button>
            <button
              type="button"
              onClick={() => void handleRegenerate()}
              disabled={generating || loading}
              className="rounded-full bg-white px-5 py-3 text-sm font-medium text-slate-950 transition hover:bg-emerald-200 disabled:cursor-not-allowed disabled:opacity-60"
            >
              {generating ? "Generating..." : "Regenerate subtitles"}
            </button>
            <button
              type="button"
              onClick={() => void handleSave()}
              disabled={saving || continuing || loading || draftSubtitles.length === 0 || !subtitlesDirty}
              className="rounded-full border border-white/10 px-5 py-3 text-sm font-medium text-white transition hover:bg-white/6 disabled:cursor-not-allowed disabled:opacity-60"
            >
              {saving ? "Saving..." : "Save edits"}
            </button>
            <button
              type="button"
              onClick={() => void handleContinue()}
              disabled={!canContinue || saving || continuing || generating}
              className="rounded-full bg-emerald-300 px-5 py-3 text-sm font-medium text-slate-950 transition hover:bg-emerald-200 disabled:cursor-not-allowed disabled:opacity-50"
            >
              {continuing ? (subtitlesDirty ? "Saving..." : "Opening Review...") : "Continue"}
            </button>
          </div>

          <div className="space-y-3">
            <div className="flex items-end justify-between gap-3">
              <div className="space-y-1">
                <p className="text-xs uppercase tracking-[0.28em] text-slate-400">
                  Subtitle preview
                </p>
                <h3 className="text-lg font-semibold text-white">
                  {draftSubtitles.length} segment{draftSubtitles.length === 1 ? "" : "s"}
                </h3>
              </div>
              <div className="text-right text-sm text-slate-300">
                <p>Total: {formatSubtitleTime(totalDuration)}</p>
                <p>Narration: {formatDuration(subtitles?.narrationDurationSeconds ?? null)}</p>
              </div>
            </div>

            {loading ? (
              <div className="rounded-[22px] border border-white/10 bg-white/5 px-4 py-6 text-sm text-slate-400">
                Loading subtitles...
              </div>
            ) : draftSubtitles.length === 0 ? (
              <div className="rounded-[22px] border border-white/10 bg-white/5 px-4 py-6 text-sm text-slate-400">
                No subtitles are available yet. Generate them from the story text.
              </div>
            ) : (
              <div className="grid gap-4">
                {draftSubtitles.map((segment, index) => (
                  <article
                    key={segment.id}
                    className="rounded-[24px] border border-white/10 bg-[rgba(7,12,21,0.45)] p-4"
                  >
                    <div className="flex flex-wrap items-center justify-between gap-3">
                      <div className="space-y-1">
                        <p className="text-xs uppercase tracking-[0.24em] text-slate-500">
                          #{index + 1}
                        </p>
                        <p className="text-sm text-slate-300">
                          {formatSubtitleTime(segment.startTimeSeconds)} -{" "}
                          {formatSubtitleTime(segment.endTimeSeconds)}
                        </p>
                      </div>
                      <p className="text-sm text-slate-300">
                        {formatDuration(segment.endTimeSeconds - segment.startTimeSeconds)}
                      </p>
                    </div>

                    <textarea
                      value={segment.text}
                      onChange={(event) => {
                        const nextText = event.target.value;
                        setDraftSubtitles((current) =>
                          current.map((item) =>
                            item.id === segment.id ? { ...item, text: nextText } : item,
                          ),
                        );
                      }}
                      rows={3}
                      className="mt-3 w-full rounded-[18px] border border-white/10 bg-slate-950/50 px-4 py-3 text-sm text-white outline-none transition placeholder:text-slate-500 focus:border-emerald-300/60"
                    />
                  </article>
                ))}
              </div>
            )}
          </div>
        </div>
      </section>

      {project ? (
        <SubtitleStyleEditor
          projectId={projectId}
          initial={project.subtitleStyle}
          sampleText={draftSubtitles[0]?.text ?? "Your subtitle style appears here."}
        />
      ) : null}
    </div>
  );
}
