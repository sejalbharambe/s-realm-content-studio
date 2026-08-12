"use client";

import { useParams, useRouter } from "next/navigation";
import { useEffect, useState } from "react";

import { MusicLibrary } from "@/components/music-library";
import { WorkflowStepper } from "@/components/workflow-stepper";
import {
  apiUrl,
  readErrorMessage,
  type MusicAsset,
  type ProjectMusicSettings,
  type VideoProject,
} from "@/lib/content-studio-api";

const STEP_LABELS = ["Story", "Voice", "Backgrounds", "Subtitles", "Music", "Review", "Render"];

export default function ProjectMusicPage() {
  const params = useParams<{ projectId: string }>();
  const router = useRouter();
  const projectId = Number(params.projectId);
  const [project, setProject] = useState<VideoProject | null>(null);
  const [tracks, setTracks] = useState<MusicAsset[]>([]);
  const [selectedId, setSelectedId] = useState<number | null>(null);
  const [volume, setVolume] = useState(15);
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    const load = async () => {
      try {
        const [projectResponse, tracksResponse, settingsResponse] = await Promise.all([
          fetch(apiUrl(`/api/projects/${projectId}`), { cache: "no-store" }),
          fetch(apiUrl("/api/music"), { cache: "no-store" }),
          fetch(apiUrl(`/api/projects/${projectId}/music`), { cache: "no-store" }),
        ]);
        for (const response of [projectResponse, tracksResponse, settingsResponse]) {
          if (!response.ok) throw new Error(await readErrorMessage(response));
        }
        const settings = (await settingsResponse.json()) as ProjectMusicSettings;
        setProject((await projectResponse.json()) as VideoProject);
        setTracks((await tracksResponse.json()) as MusicAsset[]);
        setSelectedId(settings.musicAsset?.id ?? null);
        setVolume(settings.volumePercent);
      } catch (cause) {
        setError(cause instanceof Error ? cause.message : "Unable to load project music");
      } finally {
        setLoading(false);
      }
    };
    if (Number.isFinite(projectId)) void load();
  }, [projectId]);

  const save = async () => {
    setSaving(true);
    setError(null);
    try {
      const response = await fetch(apiUrl(`/api/projects/${projectId}/music`), {
        method: "PUT",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ musicAssetId: selectedId, volumePercent: volume }),
      });
      if (!response.ok) throw new Error(await readErrorMessage(response));
      router.push(`/create/youtube/${projectId}/review`);
    } catch (cause) {
      setError(cause instanceof Error ? cause.message : "Unable to save project music");
    } finally {
      setSaving(false);
    }
  };

  return (
    <div className="mx-auto flex max-w-6xl flex-col gap-6">
      <section className="space-y-3">
        <p className="brand-kicker text-xs">Generate YouTube Video</p>
        <WorkflowStepper activeStep={5} labels={STEP_LABELS} />
        {project ? <p className="text-sm text-[color:var(--muted)]">{project.projectName}</p> : null}
      </section>

      <section className="brand-surface rounded-[32px] p-6 md:p-8">
        <div className="space-y-6">
          <div>
            <p className="brand-kicker text-xs">Music</p>
            <h1 className="mt-2 text-3xl font-semibold text-[color:var(--foreground)]">Choose background music</h1>
            <p className="mt-2 text-sm text-[color:var(--muted)]">Music loops or trims to the narration and stops before the outro.</p>
          </div>
          {error ? <div className="rounded-[20px] bg-[rgba(255,138,120,0.1)] px-4 py-3 text-sm text-[#9d3f4b]">{error}</div> : null}

          <button
            type="button"
            onClick={() => setSelectedId(null)}
            className={[
              "rounded-[22px] border px-5 py-4 text-left text-sm transition",
              selectedId == null ? "border-[rgba(99,216,210,0.55)] bg-[rgba(99,216,210,0.12)]" : "border-[rgba(116,132,170,0.18)]",
            ].join(" ")}
          >
            <span className="font-semibold text-[color:var(--foreground)]">No Music</span>
            <span className="ml-2 text-[color:var(--muted)]">Render with narration only</span>
          </button>

          {loading ? <p className="text-sm text-[color:var(--muted)]">Loading music...</p> : <MusicLibrary tracks={tracks} selectedId={selectedId} onSelect={setSelectedId} />}

          <div className="brand-panel-soft rounded-[24px] p-5">
            <div className="flex items-center justify-between gap-3">
              <label htmlFor="music-volume" className="font-medium text-[color:var(--foreground)]">Music volume</label>
              <span className="brand-badge px-3 py-1 text-xs">{volume}%</span>
            </div>
            <input id="music-volume" type="range" min="0" max="50" step="1" value={volume} onChange={(event) => setVolume(Number(event.target.value))} className="mt-4 w-full" />
          </div>

          <div className="flex flex-wrap gap-3">
            <button type="button" onClick={() => router.push(`/create/youtube/${projectId}/subtitles`)} className="brand-secondary px-5 py-3 text-sm">Back to Subtitles</button>
            <button type="button" disabled={saving || loading} onClick={() => void save()} className="brand-cta px-5 py-3 text-sm text-white disabled:opacity-50">
              {saving ? "Saving..." : "Save and Continue"}
            </button>
          </div>
        </div>
      </section>
    </div>
  );
}
