"use client";

import { useEffect, useMemo, useState, type Dispatch, type SetStateAction } from "react";
import {
  apiUrl,
  readErrorMessage,
  type YoutubeMetadata,
  type YoutubeMetadataQuality,
  type YoutubePublishingSettings,
  type YoutubeScheduleEntry,
} from "@/lib/content-studio-api";

const CATEGORY_OPTIONS = [
  { id: "24", label: "24 - Entertainment" },
  { id: "22", label: "22 - People & Blogs" },
  { id: "1", label: "1 - Film & Animation" },
  { id: "26", label: "26 - Howto & Style" },
  { id: "27", label: "27 - Education" },
];

const LANGUAGE_OPTIONS = [
  { id: "en", label: "English (en)" },
  { id: "en-US", label: "English (United States)" },
  { id: "hi", label: "Hindi (hi)" },
  { id: "es", label: "Spanish (es)" },
];

type Draft = {
  title: string;
  description: string;
  hashtags: string;
  tags: string;
  categoryId: string;
  language: string;
  madeForKids: boolean;
};

const emptyDraft = (settings: YoutubePublishingSettings | null, metadata?: YoutubeMetadata | null): Draft => ({
  title: metadata?.title ?? "",
  description: metadata?.description ?? "",
  hashtags: metadata?.hashtags.join("\n") ?? "",
  tags: metadata?.tags.join("\n") ?? "",
  categoryId: metadata?.categoryId ?? settings?.defaultCategoryId ?? "24",
  language: metadata?.language ?? settings?.defaultLanguage ?? "en",
  madeForKids: metadata?.madeForKids ?? settings?.defaultMadeForKids ?? false,
});

const splitLines = (value: string) => value.split(/\r?\n/).map(line => line.trim()).filter(Boolean);

const qualityBadges = (quality: YoutubeMetadataQuality | null) => {
  if (!quality) return null;
  return (
    <div className="flex flex-wrap gap-2 text-xs">
      <span className={`rounded-full px-3 py-1 ${quality.titleLengthWithinTargetRange ? "bg-emerald-100 text-emerald-800" : "bg-amber-100 text-amber-800"}`}>Title {quality.titleLength} chars</span>
      <span className={`rounded-full px-3 py-1 ${quality.descriptionPresent ? "bg-emerald-100 text-emerald-800" : "bg-rose-100 text-rose-800"}`}>Description {quality.descriptionPresent ? "present" : "missing"}</span>
      <span className={`rounded-full px-3 py-1 ${quality.hashtagsPresent ? "bg-emerald-100 text-emerald-800" : "bg-rose-100 text-rose-800"}`}>Hashtags {quality.hashtagsPresent ? "present" : "missing"}</span>
      <span className={`rounded-full px-3 py-1 ${quality.tagsPresent ? "bg-emerald-100 text-emerald-800" : "bg-rose-100 text-rose-800"}`}>Tags {quality.tagsPresent ? "present" : "missing"}</span>
      {quality.duplicateTitleWarning ? <span className="rounded-full bg-amber-100 px-3 py-1 text-amber-800">Duplicate title warning</span> : null}
      {quality.duplicateDescriptionWarning ? <span className="rounded-full bg-amber-100 px-3 py-1 text-amber-800">Duplicate description warning</span> : null}
    </div>
  );
};

export function YoutubeMetadataReview({
  batchId,
  entries,
  setEntries,
}: {
  batchId: number;
  entries: YoutubeScheduleEntry[];
  setEntries: Dispatch<SetStateAction<YoutubeScheduleEntry[]>>;
}) {
  const [settings, setSettings] = useState<YoutubePublishingSettings | null>(null);
  const [drafts, setDrafts] = useState<Record<number, Draft>>({});
  const [busy, setBusy] = useState(false);
  const [message, setMessage] = useState<string | null>(null);

  useEffect(() => {
    let active = true;
    void fetch(apiUrl("/api/youtube/settings"), { cache: "no-store" })
      .then(async response => {
        if (!response.ok) throw new Error(await readErrorMessage(response));
        return response.json() as Promise<YoutubePublishingSettings>;
      })
      .then(value => {
        if (active) setSettings(value);
      })
      .catch(error => {
        if (active) setMessage(error instanceof Error ? error.message : "Unable to load YouTube settings");
      });
    return () => {
      active = false;
    };
  }, []);

  useEffect(() => {
    setDrafts(current => {
      const next: Record<number, Draft> = {};
      for (const entry of entries) {
        if (!entry.generatedVideoId) continue;
        next[entry.generatedVideoId] = current[entry.generatedVideoId] ?? emptyDraft(settings, entry.metadata);
      }
      return next;
    });
  }, [entries, settings]);

  const metadataEntries = useMemo(
    () => entries.filter(entry => entry.generatedVideoId != null),
    [entries],
  );

  const updateEntryMetadata = (metadata: YoutubeMetadata) => {
    setEntries(current =>
      current.map(entry =>
        entry.generatedVideoId === metadata.generatedVideoId ? { ...entry, metadata } : entry,
      ),
    );
    setDrafts(current => ({
      ...current,
      [metadata.generatedVideoId]: emptyDraft(settings, metadata),
    }));
  };

  const updateMany = (metadatas: YoutubeMetadata[]) => {
    setEntries(current =>
      current.map(entry => {
        const metadata = metadatas.find(value => value.generatedVideoId === entry.generatedVideoId);
        return metadata ? { ...entry, metadata } : entry;
      }),
    );
    setDrafts(current => {
      const next = { ...current };
      for (const metadata of metadatas) {
        next[metadata.generatedVideoId] = emptyDraft(settings, metadata);
      }
      return next;
    });
  };

  const request = async (path: string, method: "POST" | "PUT", body?: unknown) => {
    setBusy(true);
    setMessage(null);
    try {
      const response = await fetch(apiUrl(path), {
        method,
        headers: body ? { "Content-Type": "application/json" } : undefined,
        body: body ? JSON.stringify(body) : undefined,
      });
      if (!response.ok) throw new Error(await readErrorMessage(response));
      return (await response.json()) as YoutubeMetadata | YoutubeMetadata[];
    } catch (error) {
      setMessage(error instanceof Error ? error.message : "Unable to update YouTube metadata");
      return null;
    } finally {
      setBusy(false);
    }
  };

  const generateBatch = async () => {
    const result = await request(`/api/weekly-batches/${batchId}/publishing/metadata/generate`, "POST");
    if (Array.isArray(result)) updateMany(result as YoutubeMetadata[]);
  };

  const approveAll = async () => {
    const result = await request(`/api/weekly-batches/${batchId}/publishing/metadata/approve-all`, "POST");
    if (Array.isArray(result)) updateMany(result as YoutubeMetadata[]);
  };

  const regenerate = async (metadataId: number) => {
    const result = await request(`/api/weekly-batches/${batchId}/publishing/metadata/${metadataId}/regenerate`, "POST");
    if (result && !Array.isArray(result)) updateEntryMetadata(result as YoutubeMetadata);
  };

  const save = async (metadataId: number) => {
    const draft = drafts[metadataId];
    if (!draft) return;
    const result = await request(`/api/weekly-batches/${batchId}/publishing/metadata/${metadataId}`, "PUT", {
      title: draft.title,
      description: draft.description,
      hashtags: splitLines(draft.hashtags),
      tags: splitLines(draft.tags),
      categoryId: draft.categoryId,
      language: draft.language,
      madeForKids: draft.madeForKids,
    });
    if (result && !Array.isArray(result)) updateEntryMetadata(result as YoutubeMetadata);
  };

  const approve = async (metadataId: number) => {
    const result = await request(`/api/weekly-batches/${batchId}/publishing/metadata/${metadataId}/approve`, "POST");
    if (result && !Array.isArray(result)) updateEntryMetadata(result as YoutubeMetadata);
  };

  const setDraft = (metadataId: number, patch: Partial<Draft>) => {
    setDrafts(current => ({ ...current, [metadataId]: { ...emptyDraft(settings), ...current[metadataId], ...patch } }));
  };

  return (
    <section className="brand-surface rounded-[32px] p-6 md:p-8">
      <div className="flex flex-wrap items-start justify-between gap-4">
        <div>
          <p className="brand-kicker text-xs">YouTube metadata</p>
          <h2 className="mt-2 text-2xl font-semibold">Review SEO metadata before upload</h2>
          <p className="mt-1 text-sm text-[color:var(--muted)]">This step prepares titles, descriptions, hashtags, tags, category, language, and kids-safety settings. Nothing is uploaded yet.</p>
        </div>
        <div className="flex flex-wrap gap-2">
          <button disabled={busy} onClick={() => void generateBatch()} className="brand-cta px-4 py-2 text-sm text-white">Generate YouTube Metadata</button>
          <button disabled={busy} onClick={() => void approveAll()} className="brand-secondary px-4 py-2 text-sm">Approve All Ready</button>
        </div>
      </div>

      {message ? <p className="mt-4 rounded-2xl bg-rose-50 px-4 py-3 text-sm text-rose-700">{message}</p> : null}

      <div className="mt-6 grid gap-4 md:grid-cols-2">
        {metadataEntries.map(entry => {
          const metadata = entry.metadata;
          const id = entry.generatedVideoId!;
          const draft = drafts[id] ?? emptyDraft(settings, metadata);
          return (
            <article key={entry.id} className="rounded-[26px] border border-black/5 bg-white/80 p-5 shadow-sm">
              <div className="flex flex-wrap items-start justify-between gap-3">
                <div>
                  <p className="text-xs uppercase tracking-[0.24em] text-[color:var(--muted)]">Video {entry.dailySlot} · Day {entry.productionDay}</p>
                  <h3 className="mt-1 text-lg font-semibold">{entry.projectName}</h3>
                  <p className="mt-1 text-sm text-[color:var(--muted)]">Scheduled: {entry.scheduledLocalDateTime.replace("T", " ")}</p>
                </div>
                <span className="brand-chip rounded-full px-3 py-1 text-xs">{metadata?.status ?? "DRAFT"}</span>
              </div>

              <div className="mt-4 rounded-2xl bg-gradient-to-br from-stone-900 via-stone-700 to-stone-500 p-5 text-white">
                <p className="text-xs uppercase tracking-[0.24em] text-white/70">Video preview</p>
                <p className="mt-4 text-sm text-white/80">{entry.projectName}</p>
                <p className="mt-2 line-clamp-3 text-xs text-white/70">{entry.storyText}</p>
              </div>

              <div className="mt-4 grid gap-3">
                <label className="text-sm font-medium">Title
                  <input value={draft.title} onChange={e => setDraft(id, { title: e.target.value })} className="mt-2 w-full rounded-xl border border-black/10 bg-white px-3 py-2" />
                </label>
                <label className="text-sm font-medium">Description
                  <textarea value={draft.description} onChange={e => setDraft(id, { description: e.target.value })} className="mt-2 min-h-28 w-full rounded-xl border border-black/10 bg-white px-3 py-2" />
                </label>
                <label className="text-sm font-medium">Hashtags
                  <textarea value={draft.hashtags} onChange={e => setDraft(id, { hashtags: e.target.value })} placeholder="#ShortStory&#10;#StoryTime" className="mt-2 min-h-24 w-full rounded-xl border border-black/10 bg-white px-3 py-2" />
                </label>
                <label className="text-sm font-medium">Tags
                  <textarea value={draft.tags} onChange={e => setDraft(id, { tags: e.target.value })} placeholder="short story&#10;storytime" className="mt-2 min-h-24 w-full rounded-xl border border-black/10 bg-white px-3 py-2" />
                </label>
                <div className="grid gap-3 md:grid-cols-2">
                  <label className="text-sm font-medium">Category
                    <select value={draft.categoryId} onChange={e => setDraft(id, { categoryId: e.target.value })} className="mt-2 w-full rounded-xl border border-black/10 bg-white px-3 py-2">
                      {CATEGORY_OPTIONS.map(option => <option key={option.id} value={option.id}>{option.label}</option>)}
                    </select>
                  </label>
                  <label className="text-sm font-medium">Language
                    <select value={draft.language} onChange={e => setDraft(id, { language: e.target.value })} className="mt-2 w-full rounded-xl border border-black/10 bg-white px-3 py-2">
                      {LANGUAGE_OPTIONS.map(option => <option key={option.id} value={option.id}>{option.label}</option>)}
                    </select>
                  </label>
                </div>
                <label className="flex items-center gap-2 text-sm font-medium"><input type="checkbox" checked={draft.madeForKids} onChange={e => setDraft(id, { madeForKids: e.target.checked })} />Made for kids</label>
              </div>

              <div className="mt-4">
                {qualityBadges(metadata?.quality ?? null)}
              </div>

              {metadata?.validationErrors?.length ? (
                <ul className="mt-3 space-y-1 rounded-2xl bg-rose-50 p-3 text-xs text-rose-700">
                  {metadata.validationErrors.map(error => <li key={error}>{error}</li>)}
                </ul>
              ) : null}

              <div className="mt-4 flex flex-wrap gap-2">
                <button disabled={busy} onClick={() => void (metadata ? regenerate(metadata.id) : generateBatch())} className="brand-secondary px-3 py-2 text-xs">{metadata ? "Regenerate Metadata" : "Generate Metadata"}</button>
                <button disabled={busy || !metadata} onClick={() => void save(metadata!.id)} className="brand-secondary px-3 py-2 text-xs">Save</button>
                <button disabled={busy || !metadata} onClick={() => void approve(metadata!.id)} className="brand-cta px-3 py-2 text-xs text-white">Approve</button>
              </div>
            </article>
          );
        })}
      </div>
    </section>
  );
}
