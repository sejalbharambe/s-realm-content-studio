"use client";

import type { ChangeEvent } from "react";
import { useCallback, useEffect, useRef, useState } from "react";

import { MusicLibrary } from "@/components/music-library";
import { apiUrl, readErrorMessage, type MusicAsset } from "@/lib/content-studio-api";

export default function MusicPage() {
  const inputRef = useRef<HTMLInputElement | null>(null);
  const [tracks, setTracks] = useState<MusicAsset[]>([]);
  const [loading, setLoading] = useState(true);
  const [uploading, setUploading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const loadTracks = useCallback(async () => {
    setLoading(true);
    try {
      const response = await fetch(apiUrl("/api/music"), { cache: "no-store" });
      if (!response.ok) throw new Error(await readErrorMessage(response));
      setTracks((await response.json()) as MusicAsset[]);
    } catch (cause) {
      setError(cause instanceof Error ? cause.message : "Unable to load music");
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => { void loadTracks(); }, [loadTracks]);

  const upload = async (event: ChangeEvent<HTMLInputElement>) => {
    const files = Array.from(event.target.files ?? []);
    event.target.value = "";
    if (files.length === 0) return;
    setUploading(true);
    setError(null);
    try {
      for (const file of files) {
        const form = new FormData();
        form.append("file", file);
        const response = await fetch(apiUrl("/api/music"), { method: "POST", body: form });
        if (!response.ok) throw new Error(await readErrorMessage(response));
      }
      await loadTracks();
    } catch (cause) {
      setError(cause instanceof Error ? cause.message : "Unable to upload music");
    } finally {
      setUploading(false);
    }
  };

  const remove = async (id: number) => {
    setError(null);
    const response = await fetch(apiUrl(`/api/music/${id}`), { method: "DELETE" });
    if (!response.ok) {
      setError(await readErrorMessage(response));
      return;
    }
    await loadTracks();
  };

  return (
    <div className="space-y-6">
      <section className="brand-surface rounded-[32px] px-6 py-7 md:px-8">
        <div className="flex flex-wrap items-center justify-between gap-4">
          <div>
            <p className="brand-kicker text-xs">Music</p>
            <h1 className="mt-2 text-3xl font-semibold text-[color:var(--foreground)]">Music Library</h1>
            <p className="mt-2 text-sm text-[color:var(--muted)]">Upload and preview background tracks for your projects.</p>
          </div>
          <input ref={inputRef} type="file" accept=".mp3,.wav,.m4a,.ogg,audio/*" multiple onChange={upload} className="hidden" />
          <button type="button" disabled={uploading} onClick={() => inputRef.current?.click()} className="brand-cta px-5 py-3 text-sm text-white disabled:opacity-50">
            {uploading ? "Uploading..." : "Upload Music"}
          </button>
        </div>
      </section>
      {error ? <div className="rounded-[20px] bg-[rgba(255,138,120,0.1)] px-4 py-3 text-sm text-[#9d3f4b]">{error}</div> : null}
      {loading ? <div className="brand-surface rounded-[28px] p-6 text-sm text-[color:var(--muted)]">Loading music...</div> : <MusicLibrary tracks={tracks} onDelete={(id) => void remove(id)} />}
    </div>
  );
}
