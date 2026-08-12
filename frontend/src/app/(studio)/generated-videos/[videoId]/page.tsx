"use client";

import Link from "next/link";
import { useParams } from "next/navigation";
import { useEffect, useMemo, useState } from "react";

import { EmptyState } from "@/components/empty-state";
import { LiveAudioMixPreview } from "@/components/live-audio-mix-preview";
import {
  apiUrl,
  formatBytes,
  formatDuration,
  formatUploadDate,
  readErrorMessage,
  type GeneratedVideo,
  type ProjectAudioSettings,
  type ProjectBackgrounds,
  type VideoProject,
} from "@/lib/content-studio-api";

export default function GeneratedVideoResultPage() {
  const params = useParams<{ videoId: string }>();
  const videoId = Number(params.videoId);
  const [video, setVideo] = useState<GeneratedVideo | null>(null);
  const [project, setProject] = useState<VideoProject | null>(null);
  const [backgrounds, setBackgrounds] = useState<ProjectBackgrounds | null>(null);
  const [appliedAudio, setAppliedAudio] = useState<ProjectAudioSettings | null>(null);
  const [narrationVolume, setNarrationVolume] = useState(100);
  const [originalAudioVolume, setOriginalAudioVolume] = useState(15);
  const [muteOriginalAudio, setMuteOriginalAudio] = useState(false);
  const [loading, setLoading] = useState(true);
  const [applying, setApplying] = useState(false);
  const [mediaVersion, setMediaVersion] = useState(0);
  const [error, setError] = useState<string | null>(null);
  const [notice, setNotice] = useState<string | null>(null);

  useEffect(() => {
    let active = true;
    async function load() {
      setLoading(true);
      setError(null);
      try {
        const videoResponse = await fetch(apiUrl(`/api/generated-videos/${videoId}`), { cache: "no-store" });
        if (!videoResponse.ok) throw new Error(await readErrorMessage(videoResponse));
        const loadedVideo = (await videoResponse.json()) as GeneratedVideo;
        const [projectResponse, backgroundsResponse] = await Promise.all([
          fetch(apiUrl(`/api/projects/${loadedVideo.projectId}`), { cache: "no-store" }),
          fetch(apiUrl(`/api/projects/${loadedVideo.projectId}/backgrounds`), { cache: "no-store" }),
        ]);
        if (!projectResponse.ok) throw new Error(await readErrorMessage(projectResponse));
        if (!backgroundsResponse.ok) throw new Error(await readErrorMessage(backgroundsResponse));
        const loadedProject = (await projectResponse.json()) as VideoProject;
        const loadedBackgrounds = (await backgroundsResponse.json()) as ProjectBackgrounds;
        if (!active) return;
        setVideo(loadedVideo);
        setProject(loadedProject);
        setBackgrounds(loadedBackgrounds);
        setAppliedAudio(loadedVideo.appliedAudio);
        setNarrationVolume(loadedVideo.appliedAudio.narrationVolumePercent);
        setOriginalAudioVolume(loadedVideo.appliedAudio.originalVideoAudioVolumePercent);
        setMuteOriginalAudio(loadedVideo.appliedAudio.muteOriginalVideoAudio);
      } catch (cause) {
        if (active) setError(cause instanceof Error ? cause.message : "Unable to load the generated video");
      } finally {
        if (active) setLoading(false);
      }
    }
    if (Number.isFinite(videoId)) void load();
    return () => { active = false; };
  }, [videoId]);

  const previewAudio = useMemo<ProjectAudioSettings>(() => ({
    projectId: video?.projectId ?? 0,
    narrationVolumePercent: narrationVolume,
    originalVideoAudioVolumePercent: originalAudioVolume,
    muteOriginalVideoAudio: muteOriginalAudio,
  }), [muteOriginalAudio, narrationVolume, originalAudioVolume, video?.projectId]);

  const dirty = Boolean(appliedAudio) && (
    appliedAudio!.narrationVolumePercent !== narrationVolume ||
    appliedAudio!.originalVideoAudioVolumePercent !== originalAudioVolume ||
    appliedAudio!.muteOriginalVideoAudio !== muteOriginalAudio
  );

  const reset = () => {
    if (!appliedAudio) return;
    setNarrationVolume(appliedAudio.narrationVolumePercent);
    setOriginalAudioVolume(appliedAudio.originalVideoAudioVolumePercent);
    setMuteOriginalAudio(appliedAudio.muteOriginalVideoAudio);
    setNotice(null);
  };

  const applyChanges = async () => {
    setApplying(true);
    setError(null);
    setNotice(null);
    try {
      const response = await fetch(apiUrl(`/api/generated-videos/${videoId}/audio`), {
        method: "PUT",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify(previewAudio),
      });
      if (!response.ok) throw new Error(await readErrorMessage(response));
      const updated = (await response.json()) as GeneratedVideo;
      setVideo(updated);
      setAppliedAudio(updated.appliedAudio);
      setMediaVersion(Date.now());
      setNotice("Audio changes were applied to the final video.");
      return updated;
    } catch (cause) {
      setError(cause instanceof Error ? cause.message : "Unable to apply audio changes");
      return null;
    } finally {
      setApplying(false);
    }
  };

  const download = (target: GeneratedVideo) => {
    const anchor = document.createElement("a");
    anchor.href = `${apiUrl(target.downloadUrl)}?v=${Date.now()}`;
    anchor.click();
  };

  const applyAndDownload = async () => {
    const updated = await applyChanges();
    if (updated) download(updated);
  };

  if (loading) return <section className="brand-panel rounded-[32px] px-6 py-8 text-sm text-[color:var(--muted)]">Loading generated video.</section>;
  if (error && !video) return <EmptyState title="Generated video not available." description={error} action={<Link href="/generated-videos" className="brand-cta px-4 py-2 text-sm text-white">Back to Generated Videos</Link>} />;
  if (!video || !project || !backgrounds || !project.narrationAudio) return <EmptyState title="Preview sources unavailable." description="The generated video exists, but its retained narration/background sources could not be loaded." />;

  return (
    <div className="space-y-6">
      <section className="space-y-2">
        <p className="brand-kicker text-xs">Generated Video</p>
        <h1 className="text-3xl font-semibold text-[color:var(--foreground)]">{video.fileName}</h1>
      </section>

      {error ? <div className="rounded-[22px] border border-rose-500/20 bg-rose-500/10 px-4 py-3 text-sm text-rose-700">{error}</div> : null}
      {notice ? <div className="rounded-[22px] border border-emerald-500/20 bg-emerald-500/10 px-4 py-3 text-sm text-emerald-800">{notice}</div> : null}

      <LiveAudioMixPreview
        title="Watch and adjust the generated video"
        videoUrl={`${video.streamUrl}?v=${mediaVersion}`}
        narrationUrl={project.narrationAudio.audioUrl}
        narrationDurationSeconds={project.narrationAudio.durationSeconds}
        previewDurationSeconds={video.durationSeconds ?? project.narrationAudio.durationSeconds}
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

      <section className="brand-panel-soft rounded-[26px] p-5">
        <div className="mb-5 flex flex-wrap items-center justify-between gap-3">
          <div>
            <p className="brand-kicker text-xs">Preview settings</p>
            <p className="mt-1 text-sm text-[color:var(--muted)]">Applied: Narration {appliedAudio?.narrationVolumePercent}% · Original {appliedAudio?.muteOriginalVideoAudio ? "Muted" : `${appliedAudio?.originalVideoAudioVolumePercent}%`}</p>
          </div>
          <span className={dirty ? "text-sm font-medium text-amber-700" : "text-sm text-emerald-700"}>{dirty ? "Previewing changes" : "Matches applied video"}</span>
        </div>
        <div className="grid gap-5 md:grid-cols-2">
          <label className="space-y-3 text-sm font-medium text-[color:var(--foreground)]">
            <span className="flex justify-between"><span>Narration Volume</span><span>{narrationVolume}%</span></span>
            <input aria-label="Narration Volume" type="range" min="0" max="150" value={narrationVolume} onChange={(event) => setNarrationVolume(Number(event.target.value))} className="w-full" />
          </label>
          <label className="space-y-3 text-sm font-medium text-[color:var(--foreground)]">
            <span className="flex justify-between"><span>Original Video Audio</span><span>{originalAudioVolume}%</span></span>
            <input aria-label="Original Video Audio" type="range" min="0" max="100" value={originalAudioVolume} disabled={muteOriginalAudio} onChange={(event) => setOriginalAudioVolume(Number(event.target.value))} className="w-full disabled:opacity-40" />
          </label>
        </div>
        <div className="mt-5 flex flex-wrap items-center gap-3">
          <label className="flex items-center gap-2 text-sm text-[color:var(--foreground)]"><input type="checkbox" checked={muteOriginalAudio} onChange={(event) => setMuteOriginalAudio(event.target.checked)} />Mute original video audio</label>
          <button type="button" onClick={reset} disabled={!dirty || applying} className="brand-secondary px-4 py-2 text-sm disabled:opacity-50">Reset</button>
          <button type="button" onClick={() => void applyChanges()} disabled={!dirty || applying} className="brand-cta px-4 py-2 text-sm text-white disabled:opacity-50">{applying ? "Applying..." : "Apply Changes"}</button>
        </div>
      </section>

      {dirty ? (
        <section className="rounded-[24px] border border-amber-300/50 bg-amber-50 p-5 text-amber-900">
          <p className="font-medium">You have unapplied audio changes.</p>
          <div className="mt-3 flex flex-wrap gap-3">
            <button type="button" onClick={() => void applyAndDownload()} disabled={applying} className="brand-cta px-4 py-2 text-sm text-white">Apply &amp; Download</button>
            <button type="button" onClick={() => download(video)} className="brand-secondary px-4 py-2 text-sm">Download Current Version</button>
          </div>
        </section>
      ) : null}

      <section className="brand-panel rounded-[28px] p-5">
        <div className="flex flex-wrap items-center gap-3">
          <Link href="/generated-videos" className="brand-secondary px-4 py-2 text-sm">Back to Generated Videos</Link>
          {!dirty ? <button type="button" onClick={() => download(video)} className="brand-cta px-4 py-2 text-sm text-white">Download</button> : null}
          <button type="button" disabled={dirty} onClick={() => setNotice("Upload / Publish integrations are not configured yet. The applied video is ready when an integration is added.")} className="brand-secondary px-4 py-2 text-sm disabled:cursor-not-allowed disabled:opacity-50">Upload / Publish</button>
        </div>
        <dl className="mt-5 grid gap-4 text-sm text-[color:var(--muted)] sm:grid-cols-4">
          <div><dt>Duration</dt><dd className="mt-1 text-[color:var(--foreground)]">{formatDuration(video.durationSeconds)}</dd></div>
          <div><dt>Resolution</dt><dd className="mt-1 text-[color:var(--foreground)]">{video.width && video.height ? `${video.width} × ${video.height}` : "Unknown"}</dd></div>
          <div><dt>File size</dt><dd className="mt-1 text-[color:var(--foreground)]">{video.fileSize ? formatBytes(video.fileSize) : "Pending"}</dd></div>
          <div><dt>Created</dt><dd className="mt-1 text-[color:var(--foreground)]">{formatUploadDate(video.createdAt)}</dd></div>
        </dl>
      </section>
    </div>
  );
}
