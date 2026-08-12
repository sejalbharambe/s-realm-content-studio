"use client";

import type { ChangeEvent } from "react";
import { useCallback, useEffect, useMemo, useRef, useState } from "react";

import { EmptyState } from "@/components/empty-state";
import {
  apiUrl,
  formatBytes,
  formatDimensions,
  formatDuration,
  formatUploadDate,
  readErrorMessage,
  type UploadState,
  type VideoAsset,
} from "@/lib/content-studio-api";

type ApiUploadResult = {
  success: boolean;
  error?: string;
};

export default function UploadedVideosPage() {
  const inputRef = useRef<HTMLInputElement | null>(null);
  const [assets, setAssets] = useState<VideoAsset[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [uploads, setUploads] = useState<UploadState[]>([]);

  const loadAssets = useCallback(async () => {
    setLoading(true);
    setError(null);

    try {
      const response = await fetch(apiUrl("/api/assets"), {
        cache: "no-store",
      });

      if (!response.ok) {
        throw new Error(await readErrorMessage(response));
      }

      setAssets((await response.json()) as VideoAsset[]);
    } catch (fetchError) {
      const message = fetchError instanceof Error ? fetchError.message : "Unable to load uploads";
      setError(message);
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void loadAssets();
  }, [loadAssets]);

  const updateUpload = (id: string, nextState: Partial<UploadState>) => {
    setUploads((current) =>
      current.map((upload) => (upload.id === id ? { ...upload, ...nextState } : upload)),
    );
  };

  const uploadFile = (file: File) =>
    new Promise<void>((resolve, reject) => {
      const uploadId = `${file.name}-${crypto.randomUUID()}`;

      setUploads((current) => [
        ...current,
        { id: uploadId, name: file.name, progress: 0, status: "queued" },
      ]);

      const xhr = new XMLHttpRequest();
      xhr.open("POST", apiUrl("/api/assets"));

      xhr.upload.onprogress = (event) => {
        if (!event.lengthComputable) {
          return;
        }

        updateUpload(uploadId, {
          status: "uploading",
          progress: Math.round((event.loaded / event.total) * 100),
        });
      };

      xhr.onload = () => {
        if (xhr.status >= 200 && xhr.status < 300) {
          updateUpload(uploadId, { status: "success", progress: 100 });
          resolve();
          return;
        }

        let message = "Upload failed";
        try {
          const parsed = JSON.parse(xhr.responseText) as ApiUploadResult;
          message = parsed.error ?? message;
        } catch {
          message = xhr.responseText || message;
        }

        updateUpload(uploadId, { status: "error", error: message });
        reject(new Error(message));
      };

      xhr.onerror = () => {
        const message = "Upload failed because the network request could not complete";
        updateUpload(uploadId, { status: "error", error: message });
        reject(new Error(message));
      };

      const formData = new FormData();
      formData.append("file", file);
      updateUpload(uploadId, { status: "uploading" });
      xhr.send(formData);
    });

  const handleFileSelection = async (event: ChangeEvent<HTMLInputElement>) => {
    const files = Array.from(event.target.files ?? []);
    event.target.value = "";

    if (files.length === 0) {
      return;
    }

    setError(null);

    const results = await Promise.allSettled(files.map((file) => uploadFile(file)));
    if (results.some((result) => result.status === "rejected")) {
      setError("One or more uploads could not be completed.");
    }

    await loadAssets();
  };

  const uploadCount = useMemo(
    () => uploads.filter((upload) => upload.status !== "success").length,
    [uploads],
  );

  const handleDelete = async (id: number) => {
    setError(null);

    try {
      const response = await fetch(apiUrl(`/api/assets/${id}`), { method: "DELETE" });
      if (!response.ok) {
        throw new Error(await readErrorMessage(response));
      }

      await loadAssets();
    } catch (deleteError) {
      const message = deleteError instanceof Error ? deleteError.message : "Unable to delete the video";
      setError(message);
    }
  };

  return (
    <div className="space-y-6">
      <section className="rounded-[32px] border border-white/10 bg-white/5 px-6 py-6 shadow-[0_24px_80px_rgba(0,0,0,0.18)] backdrop-blur-xl md:px-8 md:py-8">
        <div className="flex flex-col gap-5">
          <div className="space-y-2">
            <p className="text-xs uppercase tracking-[0.34em] text-emerald-200/70">Uploaded Videos</p>
            <h1 className="text-3xl font-semibold tracking-tight text-white md:text-4xl">
              Manage source videos
            </h1>
          </div>

          <div className="flex flex-wrap items-center gap-3">
            <input
              ref={inputRef}
              type="file"
              accept="video/*"
              multiple
              onChange={handleFileSelection}
              className="hidden"
            />
            <button
              type="button"
              onClick={() => inputRef.current?.click()}
              className="inline-flex items-center justify-center rounded-full bg-white px-5 py-3 text-sm font-medium text-slate-950 transition hover:bg-emerald-200"
            >
              Upload Videos
            </button>
            <button
              type="button"
              onClick={() => void loadAssets()}
              className="inline-flex items-center justify-center rounded-full border border-white/10 px-5 py-3 text-sm font-medium text-white transition hover:bg-white/6"
            >
              Refresh
            </button>
          </div>

          {error ? (
            <div className="rounded-[22px] border border-white/10 bg-white/5 px-4 py-3 text-sm text-slate-300">
              {error}
            </div>
          ) : null}

          {uploads.length > 0 ? (
            <div className="space-y-3">
              <p className="text-xs uppercase tracking-[0.28em] text-slate-400">
                Uploads in progress {uploadCount > 0 ? `(${uploadCount})` : ""}
              </p>
              <div className="space-y-3">
                {uploads.map((upload) => (
                  <div
                    key={upload.id}
                    className="rounded-[22px] border border-white/10 bg-[rgba(7,12,21,0.45)] px-4 py-4"
                  >
                    <div className="flex items-center justify-between gap-4">
                      <div>
                        <p className="text-sm font-medium text-white">{upload.name}</p>
                        <p className="text-xs uppercase tracking-[0.24em] text-slate-400">
                          {upload.status}
                          {upload.error ? ` · ${upload.error}` : ""}
                        </p>
                      </div>
                      <span className="text-sm text-slate-300">{upload.progress}%</span>
                    </div>
                    <div className="mt-3 h-1.5 overflow-hidden rounded-full bg-white/10">
                      <div
                        className="h-full rounded-full bg-emerald-400 transition-all"
                        style={{ width: `${upload.progress}%` }}
                      />
                    </div>
                  </div>
                ))}
              </div>
            </div>
          ) : null}
        </div>
      </section>

      <section className="space-y-3">
        <div className="flex items-center justify-between">
          <h2 className="text-sm uppercase tracking-[0.28em] text-slate-400">Library</h2>
          <p className="text-sm text-slate-500">
            {loading ? "Loading" : `${assets.length} video${assets.length === 1 ? "" : "s"}`}
          </p>
        </div>

        {loading ? (
          <EmptyState title="Loading uploaded videos." />
        ) : assets.length === 0 ? (
          <EmptyState title="No uploaded videos yet." />
        ) : (
          <div className="grid gap-4 xl:grid-cols-2 2xl:grid-cols-3">
            {assets.map((asset) => (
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
                      {formatDuration(asset.durationSeconds)} ·{" "}
                      {formatDimensions(asset.width, asset.height)}
                    </p>
                  </div>

                  <dl className="grid gap-3 text-sm text-slate-300 sm:grid-cols-2">
                    <div>
                      <dt className="text-xs uppercase tracking-[0.24em] text-slate-500">
                        File size
                      </dt>
                      <dd className="mt-1">{formatBytes(asset.fileSize)}</dd>
                    </div>
                    <div>
                      <dt className="text-xs uppercase tracking-[0.24em] text-slate-500">
                        Uploaded
                      </dt>
                      <dd className="mt-1">{formatUploadDate(asset.createdAt)}</dd>
                    </div>
                  </dl>

                  <div className="flex items-center justify-between gap-3">
                    <p className="text-xs text-slate-500">Stored as {asset.storedFilename}</p>
                    <button
                      type="button"
                      onClick={() => void handleDelete(asset.id)}
                      className="rounded-full border border-white/10 px-3 py-1.5 text-sm text-slate-200 transition hover:border-rose-400/40 hover:bg-rose-500/10 hover:text-rose-100"
                    >
                      Delete
                    </button>
                  </div>
                </div>
              </article>
            ))}
          </div>
        )}
      </section>
    </div>
  );
}

