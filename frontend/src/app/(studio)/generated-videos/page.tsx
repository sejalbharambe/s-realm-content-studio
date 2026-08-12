"use client";

import Link from "next/link";
import { useEffect, useState } from "react";

import { EmptyState } from "@/components/empty-state";
import {
  apiUrl,
  formatBytes,
  formatDuration,
  formatUploadDate,
  readErrorMessage,
  type GeneratedVideo,
} from "@/lib/content-studio-api";

function statusStyles(status: GeneratedVideo["status"]) {
  switch (status) {
    case "COMPLETED":
      return "border-emerald-400/20 bg-emerald-400/10 text-emerald-100";
    case "FAILED":
      return "border-rose-400/20 bg-rose-400/10 text-rose-100";
    default:
      return "border-amber-400/20 bg-amber-400/10 text-amber-100";
  }
}

export default function GeneratedVideosPage() {
  const [videos, setVideos] = useState<GeneratedVideo[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    let active = true;

    async function loadVideos() {
      setLoading(true);
      setError(null);

      try {
        const response = await fetch(apiUrl("/api/generated-videos"), { cache: "no-store" });
        if (!response.ok) {
          throw new Error(await readErrorMessage(response));
        }

        const loadedVideos = (await response.json()) as GeneratedVideo[];
        if (active) {
          setVideos(loadedVideos);
        }
      } catch (fetchError) {
        if (active) {
          setError(fetchError instanceof Error ? fetchError.message : "Unable to load generated videos");
        }
      } finally {
        if (active) {
          setLoading(false);
        }
      }
    }

    void loadVideos();

    return () => {
      active = false;
    };
  }, []);

  return (
    <div className="space-y-6">
      <section className="space-y-2">
        <p className="text-xs uppercase tracking-[0.34em] text-emerald-200/70">Generated Videos</p>
        <h1 className="text-3xl font-semibold tracking-tight text-white">Video outputs</h1>
        <p className="max-w-2xl text-sm leading-6 text-slate-300">
          Browse rendered MP4 files, preview them in the browser, or download the finished output.
        </p>
      </section>

      {error ? (
        <div className="rounded-[22px] border border-rose-500/20 bg-rose-500/10 px-4 py-3 text-sm text-rose-100">
          {error}
        </div>
      ) : null}

      {loading ? (
        <section className="rounded-[32px] border border-white/10 bg-white/5 px-6 py-8 text-sm text-slate-400 shadow-[0_24px_80px_rgba(0,0,0,0.18)] backdrop-blur-xl">
          Loading generated videos.
        </section>
      ) : videos.length === 0 ? (
        <EmptyState
          title="No generated videos yet."
          description="Render a project from the backgrounds step to create the first playable MP4."
        />
      ) : (
        <section className="grid gap-4 xl:grid-cols-2 2xl:grid-cols-3">
          {videos.map((video) => (
            <article
              key={video.id}
              className="overflow-hidden rounded-[28px] border border-white/10 bg-[rgba(7,12,21,0.55)] shadow-[0_18px_60px_rgba(0,0,0,0.18)]"
            >
              <video
                src={apiUrl(video.streamUrl)}
                preload="metadata"
                muted
                playsInline
                className="aspect-video w-full bg-black object-cover"
              />

              <div className="space-y-4 p-5">
                <div className="flex items-start justify-between gap-3">
                  <div className="space-y-1">
                    <h2 className="break-words text-base font-medium text-white">{video.fileName}</h2>
                    <p className="text-sm text-slate-400">Project #{video.projectId}</p>
                  </div>
                  <span
                    className={[
                      "rounded-full border px-3 py-1 text-[11px] uppercase tracking-[0.22em]",
                      statusStyles(video.status),
                    ].join(" ")}
                  >
                    {video.status.toLowerCase()}
                  </span>
                </div>

                <dl className="grid gap-3 text-sm text-slate-300 sm:grid-cols-2">
                  <div>
                    <dt className="text-xs uppercase tracking-[0.24em] text-slate-500">Duration</dt>
                    <dd className="mt-1">{formatDuration(video.durationSeconds)}</dd>
                  </div>
                  <div>
                    <dt className="text-xs uppercase tracking-[0.24em] text-slate-500">Resolution</dt>
                    <dd className="mt-1">
                      {video.width && video.height ? `${video.width} x ${video.height}` : "Unknown"}
                    </dd>
                  </div>
                  <div>
                    <dt className="text-xs uppercase tracking-[0.24em] text-slate-500">File size</dt>
                    <dd className="mt-1">{video.fileSize ? formatBytes(video.fileSize) : "Pending"}</dd>
                  </div>
                  <div>
                    <dt className="text-xs uppercase tracking-[0.24em] text-slate-500">Created</dt>
                    <dd className="mt-1">{formatUploadDate(video.createdAt)}</dd>
                  </div>
                </dl>

                <div className="flex flex-wrap gap-3">
                  <Link
                    href={`/generated-videos/${video.id}`}
                    className="rounded-full bg-white px-4 py-2 text-sm font-medium text-slate-950 transition hover:bg-emerald-200"
                  >
                    Preview
                  </Link>
                  <a
                    href={apiUrl(video.downloadUrl)}
                    className="rounded-full border border-white/10 px-4 py-2 text-sm font-medium text-white transition hover:bg-white/6"
                  >
                    Download
                  </a>
                </div>
              </div>
            </article>
          ))}
        </section>
      )}
    </div>
  );
}
