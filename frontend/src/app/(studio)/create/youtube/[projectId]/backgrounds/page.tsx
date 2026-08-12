"use client";

import { useParams, useRouter } from "next/navigation";
import { useCallback, useEffect, useMemo, useState } from "react";

import { WorkflowStepper } from "@/components/workflow-stepper";
import {
  apiUrl,
  formatDimensions,
  formatDuration,
  readErrorMessage,
  type ProjectBackgrounds,
  type VideoAsset,
  type VideoProject,
} from "@/lib/content-studio-api";

const STEP_LABELS = ["Story", "Voice", "Backgrounds", "Subtitles", "Review", "Render"];

type SelectionMode = "automatic" | "manual";

type DraftTimelineItem = {
  videoAssetId: number;
  sequenceOrder: number;
  durationSeconds: number;
  videoAsset: VideoAsset;
};

function resolveAssetDuration(asset: VideoAsset) {
  return asset.durationSeconds && asset.durationSeconds > 0 ? asset.durationSeconds : 1;
}

function buildDraftTimeline(assetIds: number[], assets: VideoAsset[]) {
  const resolvedAssets = new Map(assets.map((asset) => [asset.id, asset] as const));
  const timeline: DraftTimelineItem[] = [];

  assetIds.forEach((assetId, index) => {
    const asset = resolvedAssets.get(assetId);
    if (!asset) {
      return;
    }

    timeline.push({
      videoAssetId: asset.id,
      sequenceOrder: index + 1,
      durationSeconds: resolveAssetDuration(asset),
      videoAsset: asset,
    });
  });

  return timeline;
}

function calculateTotals(
  items: Array<{ durationSeconds: number }>,
  narrationDurationSeconds: number | null | undefined,
) {
  const totalDurationSeconds = items.reduce((sum, item) => sum + item.durationSeconds, 0);
  const targetDurationSeconds =
    narrationDurationSeconds && narrationDurationSeconds > 0
      ? narrationDurationSeconds
      : totalDurationSeconds;

  return {
    totalDurationSeconds,
    targetDurationSeconds,
    usableDurationSeconds: Math.min(totalDurationSeconds, targetDurationSeconds),
  };
}

export default function BackgroundsStepPage() {
  const params = useParams<{ projectId: string }>();
  const router = useRouter();
  const projectId = Number(params.projectId);
  const [project, setProject] = useState<VideoProject | null>(null);
  const [library, setLibrary] = useState<VideoAsset[]>([]);
  const [backgrounds, setBackgrounds] = useState<ProjectBackgrounds | null>(null);
  const [draftAssetIds, setDraftAssetIds] = useState<number[]>([]);
  const [selectionMode, setSelectionMode] = useState<SelectionMode>("automatic");
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const loadProject = useCallback(async () => {
    const response = await fetch(apiUrl(`/api/projects/${projectId}`), {
      cache: "no-store",
    });

    if (!response.ok) {
      throw new Error(await readErrorMessage(response));
    }

    return (await response.json()) as VideoProject;
  }, [projectId]);

  const loadBackgrounds = useCallback(async () => {
    const response = await fetch(apiUrl(`/api/projects/${projectId}/backgrounds`), {
      cache: "no-store",
    });

    if (!response.ok) {
      throw new Error(await readErrorMessage(response));
    }

    return (await response.json()) as ProjectBackgrounds;
  }, [projectId]);

  const loadLibrary = useCallback(async () => {
    const response = await fetch(apiUrl("/api/assets"), {
      cache: "no-store",
    });

    if (!response.ok) {
      throw new Error(await readErrorMessage(response));
    }

    return (await response.json()) as VideoAsset[];
  }, []);

  const loadData = useCallback(async () => {
    setLoading(true);
    setError(null);

    try {
      const [loadedProject, loadedLibrary, loadedBackgrounds] = await Promise.all([
        loadProject(),
        loadLibrary(),
        loadBackgrounds(),
      ]);

      setProject(loadedProject);
      setLibrary(loadedLibrary);
      setBackgrounds(loadedBackgrounds);
      setDraftAssetIds(loadedBackgrounds.backgrounds.map((background) => background.videoAssetId));
    } catch (fetchError) {
      const message = fetchError instanceof Error ? fetchError.message : "Unable to load backgrounds";
      setError(message);
    } finally {
      setLoading(false);
    }
  }, [loadBackgrounds, loadLibrary, loadProject]);

  useEffect(() => {
    if (Number.isFinite(projectId)) {
      void loadData();
    }
  }, [loadData, projectId]);

  const selectedCounts = useMemo(() => {
    return draftAssetIds.reduce<Record<number, number>>((counts, assetId) => {
      counts[assetId] = (counts[assetId] ?? 0) + 1;
      return counts;
    }, {});
  }, [draftAssetIds]);

  const handleAutoGenerate = async () => {
    setSaving(true);
    setError(null);

    try {
      const response = await fetch(apiUrl(`/api/projects/${projectId}/backgrounds/auto`), {
        method: "POST",
      });

      if (!response.ok) {
        throw new Error(await readErrorMessage(response));
      }

      const result = (await response.json()) as ProjectBackgrounds;
      setBackgrounds(result);
      setDraftAssetIds(result.backgrounds.map((background) => background.videoAssetId));
      setSelectionMode("automatic");
      setProject(await loadProject());
    } catch (mutationError) {
      const message =
        mutationError instanceof Error ? mutationError.message : "Unable to auto-select backgrounds";
      setError(message);
    } finally {
      setSaving(false);
    }
  };

  const handleSaveManual = async () => {
    setSaving(true);
    setError(null);

    try {
      const response = await fetch(apiUrl(`/api/projects/${projectId}/backgrounds`), {
        method: "PUT",
        headers: {
          "Content-Type": "application/json",
        },
        body: JSON.stringify({ videoAssetIds: draftAssetIds }),
      });

      if (!response.ok) {
        throw new Error(await readErrorMessage(response));
      }

      const result = (await response.json()) as ProjectBackgrounds;
      setBackgrounds(result);
      setDraftAssetIds(result.backgrounds.map((background) => background.videoAssetId));
      setProject(await loadProject());
    } catch (mutationError) {
      const message =
        mutationError instanceof Error ? mutationError.message : "Unable to save background selection";
      setError(message);
    } finally {
      setSaving(false);
    }
  };

  const handleContinue = () => {
    router.push(`/create/youtube/${projectId}/subtitles`);
  };

  const addAssetToDraft = (assetId: number) => {
    setDraftAssetIds((current) => [...current, assetId]);
  };

  const removeAssetFromDraft = (index: number) => {
    setDraftAssetIds((current) => current.filter((_, currentIndex) => currentIndex !== index));
  };

  const moveAssetInDraft = (index: number, offset: -1 | 1) => {
    setDraftAssetIds((current) => {
      const nextIndex = index + offset;
      if (nextIndex < 0 || nextIndex >= current.length) {
        return current;
      }

      const next = [...current];
      const [moved] = next.splice(index, 1);
      next.splice(nextIndex, 0, moved);
      return next;
    });
  };

  const previewItems = useMemo(() => {
    if (selectionMode === "manual") {
      return buildDraftTimeline(draftAssetIds, library);
    }

    return backgrounds?.backgrounds ?? [];
  }, [backgrounds?.backgrounds, draftAssetIds, library, selectionMode]);

  const previewSummary = useMemo(
    () => calculateTotals(previewItems, project?.narrationAudio?.durationSeconds),
    [previewItems, project?.narrationAudio?.durationSeconds],
  );

  const selectedTitle =
    selectionMode === "manual" ? "Manual timeline draft" : "Automatic background timeline";
  const hasSelectedBackgrounds = previewItems.length > 0;
  const canContinue = Boolean(project && project.narrationAudio && hasSelectedBackgrounds);

  return (
    <div className="mx-auto flex max-w-6xl flex-col gap-6">
      <section className="space-y-4">
        <div className="space-y-2">
          <p className="text-xs uppercase tracking-[0.34em] text-emerald-200/70">
            Generate YouTube Video
          </p>
          <WorkflowStepper activeStep={3} labels={STEP_LABELS} />
        </div>
      </section>

      <section className="rounded-[32px] border border-white/10 bg-white/5 px-6 py-6 shadow-[0_24px_80px_rgba(0,0,0,0.18)] backdrop-blur-xl md:px-8 md:py-8">
        <div className="flex flex-col gap-5">
          <div className="space-y-2">
            <p className="text-xs uppercase tracking-[0.34em] text-emerald-200/70">
              Background Videos
            </p>
            <h1 className="text-3xl font-semibold tracking-tight text-white md:text-4xl">
              Connect uploaded clips to the project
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
                  <p className="text-sm text-slate-400">
                    Current workflow step: Backgrounds
                  </p>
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
              <p className="text-xs uppercase tracking-[0.28em] text-slate-400">Selection mode</p>
              <h2 className="text-xl font-semibold text-white">{selectedTitle}</h2>
            </div>

            <div className="inline-flex rounded-full border border-white/10 bg-[rgba(7,12,21,0.45)] p-1">
              <button
                type="button"
                onClick={() => {
                  setSelectionMode("automatic");
                  setDraftAssetIds(backgrounds?.backgrounds.map((background) => background.videoAssetId) ?? []);
                }}
                className={[
                  "rounded-full px-4 py-2 text-sm transition",
                  selectionMode === "automatic"
                    ? "bg-white text-slate-950"
                    : "text-slate-300 hover:text-white",
                ].join(" ")}
              >
                Automatic
              </button>
              <button
                type="button"
                onClick={() => {
                  setSelectionMode("manual");
                  setDraftAssetIds(backgrounds?.backgrounds.map((background) => background.videoAssetId) ?? []);
                }}
                className={[
                  "rounded-full px-4 py-2 text-sm transition",
                  selectionMode === "manual"
                    ? "bg-white text-slate-950"
                    : "text-slate-300 hover:text-white",
                ].join(" ")}
              >
                Manual
              </button>
            </div>
          </div>

          <div className="grid gap-4 lg:grid-cols-[1.1fr_0.9fr]">
            <article className="rounded-[28px] border border-white/10 bg-[rgba(7,12,21,0.45)] p-5">
              <div className="flex flex-wrap items-center justify-between gap-3">
                <div>
                  <p className="text-xs uppercase tracking-[0.28em] text-slate-400">
                    Background Timeline
                  </p>
                  <p className="mt-1 text-sm text-slate-300">
                    {previewItems.length} clip{previewItems.length === 1 ? "" : "s"} selected
                  </p>
                </div>

                <div className="text-right text-sm text-slate-300">
                  <p>Total: {formatDuration(previewSummary.totalDurationSeconds)}</p>
                  <p>Target: {formatDuration(previewSummary.targetDurationSeconds)}</p>
                  <p>Usable: {formatDuration(previewSummary.usableDurationSeconds)}</p>
                </div>
              </div>

              <div className="mt-5">
                {previewItems.length === 0 ? (
                  <div className="rounded-[22px] border border-white/10 bg-white/5 px-4 py-6 text-sm text-slate-400">
                    No background clips selected yet.
                  </div>
                ) : (
                  <div className="flex flex-wrap gap-3">
                    {previewItems.map((background, index) => (
                      <div
                        key={`${background.videoAssetId}-${index}`}
                        className="min-w-[180px] rounded-[22px] border border-white/10 bg-white/6 px-4 py-3"
                      >
                        <div className="flex items-start justify-between gap-3">
                          <div className="space-y-1">
                            <p className="text-xs uppercase tracking-[0.24em] text-slate-400">
                              #{index + 1}
                            </p>
                            <p className="break-words text-sm font-medium text-white">
                              {background.videoAsset.originalFilename}
                            </p>
                            <p className="text-xs text-slate-400">
                              {formatDuration(background.durationSeconds)}
                            </p>
                          </div>

                          {selectionMode === "manual" ? (
                            <div className="flex flex-col gap-1">
                              <button
                                type="button"
                                onClick={() => moveAssetInDraft(index, -1)}
                                disabled={index === 0}
                                className="rounded-full border border-white/10 px-2 py-1 text-[11px] text-slate-200 disabled:opacity-40"
                              >
                                Left
                              </button>
                              <button
                                type="button"
                                onClick={() => moveAssetInDraft(index, 1)}
                                disabled={index === previewItems.length - 1}
                                className="rounded-full border border-white/10 px-2 py-1 text-[11px] text-slate-200 disabled:opacity-40"
                              >
                                Right
                              </button>
                            </div>
                          ) : null}
                        </div>

                        {selectionMode === "manual" ? (
                          <button
                            type="button"
                            onClick={() => removeAssetFromDraft(index)}
                            className="mt-3 rounded-full border border-rose-400/30 px-3 py-1.5 text-xs text-rose-100 transition hover:bg-rose-500/10"
                          >
                            Remove
                          </button>
                        ) : null}
                      </div>
                    ))}
                  </div>
                )}
              </div>

              <div className="mt-5 flex flex-wrap items-center gap-3">
                <button
                  type="button"
                  onClick={handleContinue}
                  disabled={!canContinue}
                  className="rounded-full bg-emerald-300 px-5 py-3 text-sm font-medium text-slate-950 transition hover:bg-emerald-200 disabled:cursor-not-allowed disabled:opacity-50"
                >
                  Continue
                </button>

                {selectionMode === "automatic" ? (
                  <button
                    type="button"
                    onClick={() => void handleAutoGenerate()}
                    disabled={saving || loading}
                    className="rounded-full bg-white px-5 py-3 text-sm font-medium text-slate-950 transition hover:bg-emerald-200 disabled:cursor-not-allowed disabled:opacity-60"
                  >
                    {saving ? "Generating..." : "Generate Automatically"}
                  </button>
                ) : (
                  <>
                    <button
                      type="button"
                      onClick={() => void handleSaveManual()}
                      disabled={saving || loading}
                      className="rounded-full bg-white px-5 py-3 text-sm font-medium text-slate-950 transition hover:bg-emerald-200 disabled:cursor-not-allowed disabled:opacity-60"
                    >
                      {saving ? "Saving..." : "Save Manual Selection"}
                    </button>
                    <button
                      type="button"
                      onClick={() =>
                        setDraftAssetIds(
                          backgrounds?.backgrounds.map((background) => background.videoAssetId) ?? [],
                        )
                      }
                      disabled={saving || loading}
                      className="rounded-full border border-white/10 px-5 py-3 text-sm font-medium text-white transition hover:bg-white/6 disabled:cursor-not-allowed disabled:opacity-60"
                    >
                      Reset Draft
                    </button>
                  </>
                )}
              </div>
            </article>

            <article className="rounded-[28px] border border-white/10 bg-[rgba(7,12,21,0.45)] p-5">
              <div className="space-y-1">
                <p className="text-xs uppercase tracking-[0.28em] text-slate-400">Selection details</p>
                <h3 className="text-lg font-semibold text-white">
                  {selectionMode === "manual" ? "Edit the sequence" : "Automatic selection result"}
                </h3>
                <p className="text-sm text-slate-400">
                  Choose clips in the uploaded library. The project keeps the full sequence and
                  uses the usable duration to trim later.
                </p>
              </div>

              <dl className="mt-4 grid gap-4 text-sm text-slate-300 sm:grid-cols-2">
                <div className="rounded-[20px] border border-white/8 bg-white/4 px-4 py-4">
                  <dt className="text-xs uppercase tracking-[0.24em] text-slate-500">Narration</dt>
                  <dd className="mt-1 text-white">
                    {project?.narrationAudio
                      ? formatDuration(project.narrationAudio.durationSeconds)
                      : "Not available"}
                  </dd>
                </div>
                <div className="rounded-[20px] border border-white/8 bg-white/4 px-4 py-4">
                  <dt className="text-xs uppercase tracking-[0.24em] text-slate-500">Selected</dt>
                  <dd className="mt-1 text-white">
                    {formatDuration(previewSummary.totalDurationSeconds)}
                  </dd>
                </div>
                <div className="rounded-[20px] border border-white/8 bg-white/4 px-4 py-4">
                  <dt className="text-xs uppercase tracking-[0.24em] text-slate-500">Usable</dt>
                  <dd className="mt-1 text-white">
                    {formatDuration(previewSummary.usableDurationSeconds)}
                  </dd>
                </div>
                <div className="rounded-[20px] border border-white/8 bg-white/4 px-4 py-4">
                  <dt className="text-xs uppercase tracking-[0.24em] text-slate-500">Mode</dt>
                  <dd className="mt-1 text-white capitalize">{selectionMode}</dd>
                </div>
              </dl>
            </article>
          </div>
        </div>
      </section>

      <section className="space-y-3">
        <div className="flex flex-wrap items-end justify-between gap-3">
          <div className="space-y-1">
            <p className="text-xs uppercase tracking-[0.28em] text-slate-400">Uploaded videos</p>
            <h2 className="text-xl font-semibold text-white">Choose from the library</h2>
          </div>
          <p className="text-sm text-slate-500">
            {loading ? "Loading..." : `${library.length} available clip${library.length === 1 ? "" : "s"}`}
          </p>
        </div>

        {loading ? (
          <div className="rounded-[24px] border border-white/10 bg-white/5 px-6 py-8 text-sm text-slate-400">
            Loading project backgrounds and uploaded videos.
          </div>
        ) : library.length === 0 ? (
          <div className="rounded-[24px] border border-white/10 bg-white/5 px-6 py-8 text-sm text-slate-400">
            No uploaded videos are available yet.
          </div>
        ) : (
          <div className="grid gap-4 xl:grid-cols-2 2xl:grid-cols-3">
            {library.map((asset) => {
              const selectedCount = selectedCounts[asset.id] ?? 0;

              return (
                <article
                  key={asset.id}
                  className="overflow-hidden rounded-[28px] border border-white/10 bg-[rgba(7,12,21,0.55)] shadow-[0_18px_60px_rgba(0,0,0,0.18)]"
                >
                  <video
                    controls
                    preload="metadata"
                    src={apiUrl(asset.previewUrl)}
                    className="aspect-video w-full bg-black object-cover"
                  />

                  <div className="space-y-4 p-5">
                    <div className="space-y-1">
                      <h3 className="break-words text-base font-medium text-white">
                        {asset.originalFilename}
                      </h3>
                      <p className="text-sm text-slate-400">
                        {formatDuration(asset.durationSeconds)} -{" "}
                        {formatDimensions(asset.width, asset.height)}
                      </p>
                    </div>

                    <dl className="grid gap-3 text-sm text-slate-300 sm:grid-cols-2">
                      <div>
                        <dt className="text-xs uppercase tracking-[0.24em] text-slate-500">
                          Repeats in draft
                        </dt>
                        <dd className="mt-1">{selectedCount}</dd>
                      </div>
                      <div>
                        <dt className="text-xs uppercase tracking-[0.24em] text-slate-500">
                          Duration
                        </dt>
                        <dd className="mt-1">{formatDuration(asset.durationSeconds)}</dd>
                      </div>
                    </dl>

                    {selectionMode === "manual" ? (
                      <button
                        type="button"
                        onClick={() => addAssetToDraft(asset.id)}
                        className="rounded-full bg-white px-4 py-2 text-sm font-medium text-slate-950 transition hover:bg-emerald-200"
                      >
                        Add clip
                      </button>
                    ) : (
                      <p className="text-xs text-slate-500">
                        Switch to manual mode to edit this timeline.
                      </p>
                    )}
                  </div>
                </article>
              );
            })}
          </div>
        )}
      </section>
    </div>
  );
}
