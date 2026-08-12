"use client";

import { useParams, useRouter } from "next/navigation";
import { useCallback, useEffect, useMemo, useState } from "react";

import { WorkflowStepper } from "@/components/workflow-stepper";
import { LiveAudioMixPreview } from "@/components/live-audio-mix-preview";
import { TransitionSelector, transitionName } from "@/components/transition-selector";
import {
  DEFAULT_TRANSITION_DURATION,
  initialTransitionDuration,
  runTransitionRenderWorkflow,
} from "@/lib/transition-settings";
import {
  apiUrl,
  formatDuration,
  readErrorMessage,
  type BrandSettings,
  type GeneratedVideo,
  type ProjectBackgrounds,
  type ProjectSubtitles,
  type ProjectAudioSettings,
  type TransitionType,
  type VideoProject,
} from "@/lib/content-studio-api";

const STEP_LABELS = ["Story", "Voice", "Backgrounds", "Subtitles", "Review", "Render"];

export default function ReviewStepPage() {
  const params = useParams<{ projectId: string }>();
  const router = useRouter();
  const projectId = Number(params.projectId);

  const [project, setProject] = useState<VideoProject | null>(null);
  const [backgrounds, setBackgrounds] = useState<ProjectBackgrounds | null>(null);
  const [subtitles, setSubtitles] = useState<ProjectSubtitles | null>(null);
  const [brandSettings, setBrandSettings] = useState<BrandSettings | null>(null);
  const [subtitlesEnabled, setSubtitlesEnabled] = useState(true);
  const [transitionType, setTransitionType] = useState<TransitionType>("CROSSFADE");
  const [transitionDurationSeconds, setTransitionDurationSeconds] = useState(DEFAULT_TRANSITION_DURATION);
  const [narrationVolume, setNarrationVolume] = useState(100);
  const [originalAudioVolume, setOriginalAudioVolume] = useState(15);
  const [muteOriginalAudio, setMuteOriginalAudio] = useState(false);
  const [savedAudio, setSavedAudio] = useState<ProjectAudioSettings | null>(null);
  const [audioSaving, setAudioSaving] = useState(false);
  const [audioSaved, setAudioSaved] = useState(false);
  const [loading, setLoading] = useState(true);
  const [rendering, setRendering] = useState(false);
  const [redirectVideoId, setRedirectVideoId] = useState<number | null>(null);
  const [error, setError] = useState<string | null>(null);

  const loadProject = useCallback(async () => {
    const response = await fetch(apiUrl(`/api/projects/${projectId}`), { cache: "no-store" });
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

  const loadSubtitles = useCallback(async () => {
    const response = await fetch(apiUrl(`/api/projects/${projectId}/subtitles`), {
      cache: "no-store",
    });
    if (!response.ok) {
      throw new Error(await readErrorMessage(response));
    }
    return (await response.json()) as ProjectSubtitles;
  }, [projectId]);

  const loadBrandSettings = useCallback(async () => {
    const response = await fetch(apiUrl("/api/brand-settings"), {
      cache: "no-store",
    });
    if (!response.ok) {
      throw new Error(await readErrorMessage(response));
    }
    return (await response.json()) as BrandSettings;
  }, []);

  const loadData = useCallback(async () => {
    setLoading(true);
    setError(null);

    try {
      const [loadedProject, loadedBackgrounds, loadedSubtitles, loadedBrandSettings] = await Promise.all([
        loadProject(),
        loadBackgrounds(),
        loadSubtitles(),
        loadBrandSettings(),
      ]);

      setProject(loadedProject);
      setBackgrounds(loadedBackgrounds);
      setSubtitles(loadedSubtitles);
      setBrandSettings(loadedBrandSettings);
      setSubtitlesEnabled(loadedSubtitles.subtitles.length > 0);
      setTransitionType((loadedProject.transitionType as TransitionType | null) ?? "CROSSFADE");
      setTransitionDurationSeconds(initialTransitionDuration(loadedProject.transitionDurationSeconds));
      setNarrationVolume(loadedProject.audio.narrationVolumePercent);
      setOriginalAudioVolume(loadedProject.audio.originalVideoAudioVolumePercent);
      setMuteOriginalAudio(loadedProject.audio.muteOriginalVideoAudio);
      setSavedAudio(loadedProject.audio);
    } catch (fetchError) {
      const message = fetchError instanceof Error ? fetchError.message : "Unable to load review data";
      setError(message);
    } finally {
      setLoading(false);
    }
  }, [loadBackgrounds, loadBrandSettings, loadProject, loadSubtitles]);

  useEffect(() => {
    if (Number.isFinite(projectId)) {
      void loadData();
    }
  }, [loadData, projectId]);

  useEffect(() => {
    if (redirectVideoId == null) {
      return;
    }

    router.replace(`/generated-videos/${redirectVideoId}`);
  }, [redirectVideoId, router]);

  const totalBackgroundDuration = useMemo(
    () => backgrounds?.totalDurationSeconds ?? 0,
    [backgrounds?.totalDurationSeconds],
  );

  const previewAudio = useMemo<ProjectAudioSettings>(() => ({
    projectId,
    narrationVolumePercent: narrationVolume,
    originalVideoAudioVolumePercent: originalAudioVolume,
    muteOriginalVideoAudio: muteOriginalAudio,
  }), [muteOriginalAudio, narrationVolume, originalAudioVolume, projectId]);

  const audioDirty = Boolean(savedAudio) && (
    savedAudio!.narrationVolumePercent !== narrationVolume ||
    savedAudio!.originalVideoAudioVolumePercent !== originalAudioVolume ||
    savedAudio!.muteOriginalVideoAudio !== muteOriginalAudio
  );

  const maximumTransitionDuration = useMemo(() => Math.max(
    0.2,
    Math.min(
      1.5,
      backgrounds?.backgrounds.length
        ? Math.min(...backgrounds.backgrounds.map(item => item.durationSeconds)) - 0.05
        : 1.5,
    ),
  ), [backgrounds]);

  const handleGenerateVideo = async () => {
    setError(null);

    try {
      const generatedVideo = await runTransitionRenderWorkflow({
        transitionType,
        transitionDurationSeconds,
        clipSafeMaximum: maximumTransitionDuration,
        onValidated: () => setRendering(true),
        saveTransition: async transitionRequest => {
          const response = await fetch(apiUrl(`/api/projects/${projectId}/transitions`), {
            method: "PUT",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify(transitionRequest),
          });
          if (!response.ok) throw new Error(await readErrorMessage(response));
        },
        saveOtherSettings: saveAudioSettings,
        render: async () => {
          const response = await fetch(apiUrl(`/api/projects/${projectId}/render`), {
            method: "POST",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify({ subtitlesEnabled }),
          });
          if (!response.ok) throw new Error(await readErrorMessage(response));
          return (await response.json()) as GeneratedVideo;
        },
      });
      setRedirectVideoId(generatedVideo.id);
    } catch (mutationError) {
      const message = mutationError instanceof Error ? mutationError.message : "Unable to render video";
      setError(message);
      setRedirectVideoId(null);
    } finally {
      setRendering(false);
    }
  };

  const saveAudioSettings = async () => {
    const response = await fetch(apiUrl(`/api/projects/${projectId}/audio`), {
      method: "PUT",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        narrationVolumePercent: narrationVolume,
        originalVideoAudioVolumePercent: originalAudioVolume,
        muteOriginalVideoAudio: muteOriginalAudio,
      }),
    });
    if (!response.ok) throw new Error(await readErrorMessage(response));
    const persisted = (await response.json()) as ProjectAudioSettings;
    setSavedAudio(persisted);
    setAudioSaved(true);
    return persisted;
  };

  const resetAudioPreview = () => {
    if (!savedAudio) return;
    setNarrationVolume(savedAudio.narrationVolumePercent);
    setOriginalAudioVolume(savedAudio.originalVideoAudioVolumePercent);
    setMuteOriginalAudio(savedAudio.muteOriginalVideoAudio);
    setAudioSaved(false);
  };

  const handleSaveAudio = async () => {
    setAudioSaving(true);
    setAudioSaved(false);
    setError(null);
    try {
      await saveAudioSettings();
      setAudioSaved(true);
    } catch (cause) {
      setError(cause instanceof Error ? cause.message : "Unable to save audio settings");
    } finally {
      setAudioSaving(false);
    }
  };

  return (
    <div className="mx-auto flex max-w-6xl flex-col gap-6">
      <section className="space-y-4">
        <div className="space-y-2">
          <p className="brand-kicker text-xs">
            Generate YouTube Video
          </p>
          <WorkflowStepper activeStep={5} labels={STEP_LABELS} />
        </div>
      </section>

      <section className="rounded-[32px] border border-white/10 bg-white/5 px-6 py-6 shadow-[0_24px_80px_rgba(0,0,0,0.18)] backdrop-blur-xl md:px-8 md:py-8">
        <div className="flex flex-col gap-5">
          <div className="space-y-2">
            <p className="brand-kicker text-xs">Review</p>
            <h1 className="text-3xl font-semibold tracking-tight text-[color:var(--foreground)] md:text-4xl">
              Final checks before rendering
            </h1>
          </div>

          {error ? (
            <div className="rounded-[22px] border border-rose-500/20 bg-rose-500/10 px-4 py-3 text-sm text-rose-100">
              {error}
            </div>
          ) : null}

          <div className="grid gap-4 lg:grid-cols-[1.2fr_0.8fr]">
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
                <p className="text-xs uppercase tracking-[0.28em] text-slate-400">Summary</p>
                <dl className="grid gap-3 text-sm text-slate-300">
                  <div>
                    <dt className="text-xs uppercase tracking-[0.24em] text-slate-500">Narration</dt>
                    <dd className="mt-1">
                      {project?.narrationAudio
                        ? formatDuration(project.narrationAudio.durationSeconds)
                        : "Not available"}
                    </dd>
                  </div>
                  <div>
                    <dt className="text-xs uppercase tracking-[0.24em] text-slate-500">Narration Volume</dt>
                    <dd className="mt-1">{narrationVolume}%</dd>
                  </div>
                  <div>
                    <dt className="text-xs uppercase tracking-[0.24em] text-slate-500">Original Video Audio</dt>
                    <dd className="mt-1">{originalAudioVolume}%</dd>
                  </div>
                  <div>
                    <dt className="text-xs uppercase tracking-[0.24em] text-slate-500">Original Audio</dt>
                    <dd className="mt-1">{muteOriginalAudio ? "Muted" : "Enabled"}</dd>
                  </div>
                  <div>
                    <dt className="text-xs uppercase tracking-[0.24em] text-slate-500">
                      Backgrounds
                    </dt>
                    <dd className="mt-1">
                      {backgrounds?.backgrounds.length ?? 0} selected,{" "}
                      {formatDuration(totalBackgroundDuration)}
                    </dd>
                  </div>
                  <div>
                    <dt className="text-xs uppercase tracking-[0.24em] text-slate-500">
                      Subtitle segments
                    </dt>
                    <dd className="mt-1">{subtitles?.subtitles.length ?? 0}</dd>
                  </div>
                  <div className="flex items-center justify-between gap-3">
                    <dt className="text-xs uppercase tracking-[0.24em] text-slate-500">
                      Subtitles
                    </dt>
                    <button
                      type="button"
                      onClick={() => setSubtitlesEnabled((current) => !current)}
                      className="rounded-full border border-white/10 px-3 py-1 text-xs uppercase tracking-[0.24em] text-slate-200 transition hover:bg-white/6"
                    >
                      {subtitlesEnabled ? "Enabled" : "Disabled"}
                    </button>
                  </div>
                  <div>
                    <dt className="text-xs uppercase tracking-[0.24em] text-slate-500">
                      Transition
                    </dt>
                    <dd className="mt-1">{transitionName(transitionType)}</dd>
                  </div>
                  <div>
                    <dt className="text-xs uppercase tracking-[0.24em] text-slate-500">
                      Duration
                    </dt>
                    <dd className="mt-1">{transitionType === "NONE" ? "—" : `${transitionDurationSeconds}s`}</dd>
                  </div>
                  <div>
                    <dt className="text-xs uppercase tracking-[0.24em] text-slate-500">Subtitle Style</dt>
                    <dd className="mt-1">{project?.subtitleStyle.fontFamily} · {project?.subtitleStyle.fontSize} · {project?.subtitleStyle.position.toLowerCase()}</dd>
                  </div>
                  <div>
                    <dt className="text-xs uppercase tracking-[0.24em] text-slate-500">Subtitle Mode</dt>
                    <dd className="mt-1">{project?.subtitleStyle.displayMode === "WORD_BY_WORD" ? "Word by word" : "Sentence"}</dd>
                  </div>
                  <div>
                    <dt className="text-xs uppercase tracking-[0.24em] text-slate-500">Outro</dt>
                    <dd className="mt-1">
                      {brandSettings?.outroAsset
                        ? brandSettings.outroAsset.originalFilename
                        : "Not configured"}
                    </dd>
                  </div>
                </dl>
              </div>
            </article>
          </div>

          <TransitionSelector
            value={transitionType}
            duration={transitionDurationSeconds}
            maxDuration={maximumTransitionDuration}
            onChange={setTransitionType}
            onDurationChange={setTransitionDurationSeconds}
          />

          {project?.narrationAudio && backgrounds ? (
            <>
              <LiveAudioMixPreview
                title="Watch and monitor the mix"
                narrationUrl={project.narrationAudio.audioUrl}
                narrationDurationSeconds={project.narrationAudio.durationSeconds}
                backgrounds={backgrounds.backgrounds}
                settings={previewAudio}
              />
              <LiveAudioMixPreview
                title="Quick audio-only check"
                narrationUrl={project.narrationAudio.audioUrl}
                narrationDurationSeconds={project.narrationAudio.durationSeconds}
                backgrounds={backgrounds.backgrounds}
                settings={previewAudio}
                audioOnly
              />
            </>
          ) : null}

          <section className="brand-panel-soft rounded-[26px] p-5">
            <div className="mb-4 flex items-center justify-between gap-3">
              <p className="brand-kicker text-xs">Preview audio settings</p>
              {audioDirty ? <span className="text-xs font-medium text-amber-700">Previewing changes</span> : <span className="text-xs text-[color:var(--muted)]">Matches saved settings</span>}
            </div>
            <div className="grid gap-5 md:grid-cols-2">
              <label className="space-y-3 text-sm font-medium text-[color:var(--foreground)]">
                <span className="flex justify-between"><span>Narration Volume</span><span>{narrationVolume}%</span></span>
                <input type="range" min="0" max="150" value={narrationVolume} onChange={(event) => { setNarrationVolume(Number(event.target.value)); setAudioSaved(false); }} className="w-full" />
              </label>
              <label className="space-y-3 text-sm font-medium text-[color:var(--foreground)]">
                <span className="flex justify-between"><span>Original Video Audio</span><span>{originalAudioVolume}%</span></span>
                <input type="range" min="0" max="100" value={originalAudioVolume} disabled={muteOriginalAudio} onChange={(event) => { setOriginalAudioVolume(Number(event.target.value)); setAudioSaved(false); }} className="w-full disabled:opacity-40" />
              </label>
            </div>
            <div className="mt-5 flex flex-wrap items-center gap-4">
              <label className="flex items-center gap-2 text-sm text-[color:var(--foreground)]">
                <input type="checkbox" checked={muteOriginalAudio} onChange={(event) => { setMuteOriginalAudio(event.target.checked); setAudioSaved(false); }} />
                Mute original video audio
              </label>
              <button type="button" disabled={audioSaving} onClick={() => void handleSaveAudio()} className="brand-secondary px-4 py-2 text-sm disabled:opacity-50">
                {audioSaving ? "Saving..." : audioSaved ? "Saved" : "Save audio settings"}
              </button>
              <button type="button" disabled={!audioDirty || audioSaving} onClick={resetAudioPreview} className="brand-secondary px-4 py-2 text-sm disabled:opacity-50">
                Reset
              </button>
            </div>
          </section>

          <div className="flex flex-wrap gap-3">
            <button
              type="button"
              onClick={() => router.push(`/create/youtube/${projectId}/subtitles`)}
              className="brand-secondary px-5 py-3 text-sm font-medium"
            >
              Back to Subtitles
            </button>
            <button
              type="button"
              onClick={() => void handleGenerateVideo()}
              disabled={rendering || loading || !project?.narrationAudio}
              className="brand-cta px-5 py-3 text-sm font-medium text-white disabled:opacity-50"
            >
              {rendering ? "Rendering..." : "Generate Video"}
            </button>
          </div>
        </div>
      </section>
    </div>
  );
}
