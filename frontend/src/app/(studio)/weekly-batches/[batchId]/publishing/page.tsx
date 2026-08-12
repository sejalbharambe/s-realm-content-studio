"use client";

import Link from "next/link";
import { useParams } from "next/navigation";
import { useCallback, useEffect, useMemo, useState } from "react";
import { YoutubeMetadataReview } from "@/components/youtube-metadata-review";
import {
  apiUrl,
  readErrorMessage,
  type WeeklyBatch,
  type YoutubeConnection,
  type YoutubeScheduleEntry,
} from "@/lib/content-studio-api";

const DAYS = ["Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday"];

const timeFormatter = (timezone: string) =>
  new Intl.DateTimeFormat("en-US", { timeZone: timezone, hour: "numeric", minute: "2-digit" });

const dateTimeFormatter = (timezone: string) =>
  new Intl.DateTimeFormat("en-US", {
    timeZone: timezone,
    month: "short",
    day: "numeric",
    hour: "numeric",
    minute: "2-digit",
  });

const formatScheduledTime = (entry: YoutubeScheduleEntry) => timeFormatter(entry.timezone).format(new Date(entry.scheduledAt));

const statusLabel = (status: YoutubeScheduleEntry["status"]) => {
  switch (status) {
    case "READY":
      return "Ready";
    case "UPLOADING":
      return "Uploading";
    case "UPLOADED":
      return "Uploaded";
    case "SCHEDULED":
      return "Scheduled";
    case "PUBLISHED":
      return "Published";
    case "FAILED":
      return "Failed";
    case "NEEDS_RESCHEDULE":
      return "Needs reschedule";
    case "CANCELLED":
      return "Cancelled";
    default:
      return "Draft";
  }
};

const canUploadEntry = (entry: YoutubeScheduleEntry, connection: YoutubeConnection | null) => {
  if (!connection?.connected || !connection.uploadScopeGranted || !connection.publishingEnabled) {
    return false;
  }
  if (!entry.generatedVideoId || entry.metadata?.status !== "APPROVED") {
    return false;
  }
  if (entry.youtubeVideoId) {
    return false;
  }
  return new Date(entry.scheduledAt).getTime() > Date.now();
};

const uploadProgressLabel = (entry: YoutubeScheduleEntry) => {
  if (entry.status !== "UPLOADING") {
    return null;
  }
  if (entry.uploadBytesUploaded != null && entry.uploadTotalBytes != null && entry.uploadTotalBytes > 0) {
    const percent = Math.min(100, Math.round((entry.uploadBytesUploaded / entry.uploadTotalBytes) * 100));
    return `Uploading ${percent}%`;
  }
  return "Uploading";
};

export default function PublishingSchedulePage() {
  const params = useParams<{ batchId: string }>();
  const batchId = Number(params.batchId);
  const [batch, setBatch] = useState<WeeklyBatch | null>(null);
  const [entries, setEntries] = useState<YoutubeScheduleEntry[]>([]);
  const [connection, setConnection] = useState<YoutubeConnection | null>(null);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [confirmWeek, setConfirmWeek] = useState(false);

  const load = useCallback(async () => {
    const [batchResponse, scheduleResponse, connectionResponse] = await Promise.all([
      fetch(apiUrl(`/api/weekly-batches/${batchId}`), { cache: "no-store" }),
      fetch(apiUrl(`/api/weekly-batches/${batchId}/publishing`), { cache: "no-store" }),
      fetch(apiUrl("/api/youtube/connection"), { cache: "no-store" }),
    ]);
    if (!batchResponse.ok) throw new Error(await readErrorMessage(batchResponse));
    if (!scheduleResponse.ok) throw new Error(await readErrorMessage(scheduleResponse));
    setBatch((await batchResponse.json()) as WeeklyBatch);
    setEntries((await scheduleResponse.json()) as YoutubeScheduleEntry[]);
    if (connectionResponse.ok) {
      setConnection((await connectionResponse.json()) as YoutubeConnection);
    }
  }, [batchId]);

  useEffect(() => {
    void load().catch(error => setError(error instanceof Error ? error.message : "Unable to load publishing page"));
  }, [load]);

  const eligibleUploads = useMemo(
    () => entries.filter(entry => canUploadEntry(entry, connection)),
    [entries, connection],
  );

  const replaceEntry = (updated: YoutubeScheduleEntry) => {
    setEntries(current => current.map(entry => (entry.id === updated.id ? updated : entry)));
  };

  const requestOne = async (path: string) => {
    setBusy(true);
    setError(null);
    try {
      const response = await fetch(apiUrl(path), { method: "POST" });
      if (!response.ok) throw new Error(await readErrorMessage(response));
      replaceEntry((await response.json()) as YoutubeScheduleEntry);
    } catch (requestError) {
      setError(requestError instanceof Error ? requestError.message : "Unable to update YouTube publishing");
    } finally {
      setBusy(false);
    }
  };

  const requestMany = async (path: string) => {
    setBusy(true);
    setError(null);
    try {
      const response = await fetch(apiUrl(path), { method: "POST" });
      if (!response.ok) throw new Error(await readErrorMessage(response));
      setEntries((await response.json()) as YoutubeScheduleEntry[]);
    } catch (requestError) {
      setError(requestError instanceof Error ? requestError.message : "Unable to update YouTube publishing");
    } finally {
      setBusy(false);
    }
  };

  const edit = async (entry: YoutubeScheduleEntry, value: string) => {
    setBusy(true);
    setError(null);
    try {
      const response = await fetch(apiUrl(`/api/weekly-batches/${batchId}/publishing/${entry.id}`), {
        method: "PUT",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ scheduledLocalDateTime: value }),
      });
      if (!response.ok) throw new Error(await readErrorMessage(response));
      replaceEntry((await response.json()) as YoutubeScheduleEntry);
    } catch (requestError) {
      setError(requestError instanceof Error ? requestError.message : "Unable to update schedule");
    } finally {
      setBusy(false);
    }
  };

  const uploadEntry = async (entry: YoutubeScheduleEntry) => {
    await requestOne(`/api/weekly-batches/${batchId}/publishing/${entry.id}${entry.status === "FAILED" || entry.status === "NEEDS_RESCHEDULE" ? "/retry" : "/upload"}`);
  };

  const uploadWeek = async () => {
    setConfirmWeek(false);
    await requestMany(`/api/weekly-batches/${batchId}/publishing/upload-week`);
  };

  const retryFailed = async () => {
    await requestMany(`/api/weekly-batches/${batchId}/publishing/retry-failed-uploads`);
  };

  const refreshStatus = async () => {
    await requestMany(`/api/weekly-batches/${batchId}/publishing/refresh-status`);
  };

  const weekLabel = batch ? `${DAYS[0]} - ${DAYS[DAYS.length - 1]}` : "Monday - Sunday";

  return (
    <div className="space-y-6">
      <section className="brand-surface rounded-[32px] p-6 md:p-8">
        <div className="flex flex-wrap items-start justify-between gap-4">
          <div>
            <p className="brand-kicker text-xs">YouTube publishing</p>
            <h1 className="mt-2 text-3xl font-semibold">{batch?.name ?? "Weekly publishing"}</h1>
            <p className="mt-2 text-sm text-[color:var(--muted)]">
              Scheduled times are stored in {entries[0]?.timezone ?? "the configured timezone"} and reused for upload
              and YouTube publishAt. Nothing is uploaded unless publishing is enabled.
            </p>
          </div>
          <div className="flex flex-wrap gap-2">
            <span className="brand-chip rounded-full px-4 py-2 text-sm">
              {connection?.connected ? "Connected" : "Not Connected"}
            </span>
            <span className="brand-chip rounded-full px-4 py-2 text-sm">
              {connection?.publishingEnabled ? "Publishing enabled" : "Publishing disabled"}
            </span>
          </div>
        </div>

        {connection?.connected && connection.reconnectRequired ? (
          <p className="mt-4 rounded-2xl bg-amber-50 px-4 py-3 text-sm text-amber-800">
            YouTube reconnection required to enable publishing.
          </p>
        ) : null}

        {connection?.connected && !connection.uploadScopeGranted ? (
          <p className="mt-4 rounded-2xl bg-amber-50 px-4 py-3 text-sm text-amber-800">
            Upload scope is missing. Reconnect YouTube before uploading videos.
          </p>
        ) : null}

        {error ? <p className="mt-4 rounded-2xl bg-rose-50 px-4 py-3 text-sm text-rose-700">{error}</p> : null}

        <div className="mt-5 flex flex-wrap gap-3">
          {entries.length === 0 ? (
            <button
              disabled={busy || batch?.status !== "COMPLETED"}
              onClick={() => void requestMany(`/api/weekly-batches/${batchId}/publishing`)}
              className="brand-cta px-5 py-3 text-sm text-white"
            >
              Prepare YouTube Schedule
            </button>
          ) : (
            <button
              disabled={busy}
              onClick={() => void requestMany(`/api/weekly-batches/${batchId}/publishing/regenerate`)}
              className="brand-secondary px-5 py-3 text-sm"
            >
              Regenerate Times
            </button>
          )}
          <button
            disabled={busy || eligibleUploads.length === 0}
            onClick={() => setConfirmWeek(true)}
            className="brand-cta px-5 py-3 text-sm text-white"
          >
            Upload &amp; Schedule Week
          </button>
          <button disabled={busy} onClick={() => void retryFailed()} className="brand-secondary px-5 py-3 text-sm">
            Retry Failed Uploads
          </button>
          <button disabled={busy} onClick={() => void refreshStatus()} className="brand-secondary px-5 py-3 text-sm">
            Refresh YouTube Status
          </button>
          <Link href={`/weekly-batches/${batchId}`} className="brand-secondary px-5 py-3 text-sm">
            Back to batch
          </Link>
        </div>
      </section>

      {DAYS.map((day, index) => {
        const dayEntries = entries.filter(entry => entry.productionDay === index + 1);
        if (!dayEntries.length) return null;
        return (
          <section key={day} className="brand-surface rounded-[28px] p-5">
            <h2 className="text-sm font-semibold uppercase tracking-[0.24em]">{day}</h2>
            <div className="mt-4 grid gap-3 md:grid-cols-3">
              {dayEntries.map(entry => {
                const uploadLabel = uploadProgressLabel(entry);
                const canUpload = canUploadEntry(entry, connection);
                const openYouTube = entry.youtubeVideoId ? `https://www.youtube.com/watch?v=${entry.youtubeVideoId}` : null;
                return (
                  <article key={entry.id} className="brand-panel-soft rounded-2xl p-4">
                    <div className="rounded-2xl bg-gradient-to-br from-stone-900 via-stone-700 to-stone-500 p-4 text-white">
                      <p className="text-xs uppercase tracking-[0.24em] text-white/70">Video preview</p>
                      <p className="mt-3 text-sm font-medium">{entry.projectName}</p>
                      <p className="mt-2 line-clamp-3 text-xs text-white/75">{entry.storyText}</p>
                    </div>

                    <p className="mt-4 font-semibold">Video {entry.dailySlot}</p>
                    <p className="mt-1 text-sm text-[color:var(--muted)]">Scheduled: {formatScheduledTime(entry)}</p>
                    <p className="mt-1 text-xs text-[color:var(--muted)]">
                      {dateTimeFormatter(entry.timezone).format(new Date(entry.scheduledAt))}
                    </p>
                    <p className="mt-2 text-xs text-[color:var(--muted)]">Status: {statusLabel(entry.status)}</p>
                    {uploadLabel ? <p className="mt-1 text-xs text-amber-700">{uploadLabel}</p> : null}
                    {entry.failureReason ? <p className="mt-1 text-xs text-rose-700">{entry.failureReason}</p> : null}
                    {entry.metadata ? <p className="mt-2 text-xs text-[color:var(--muted)]">Metadata: {entry.metadata.status}</p> : null}

                    <input
                      type="datetime-local"
                      value={entry.scheduledLocalDateTime.slice(0, 16)}
                      disabled={busy || !["READY", "DRAFT"].includes(entry.status)}
                      onChange={e => void edit(entry, e.target.value)}
                      className="mt-4 w-full rounded-xl border border-black/10 bg-white px-3 py-2 text-sm"
                    />

                    <div className="mt-4 flex flex-wrap gap-2">
                      {entry.youtubeVideoId && openYouTube ? (
                        <a href={openYouTube} target="_blank" rel="noreferrer" className="brand-secondary px-4 py-2 text-xs">
                          Open on YouTube
                        </a>
                      ) : null}
                      <button
                        disabled={busy || !canUpload}
                        onClick={() => void uploadEntry(entry)}
                        className="brand-cta px-4 py-2 text-xs text-white"
                      >
                        {entry.status === "FAILED" || entry.status === "NEEDS_RESCHEDULE" ? "Retry" : "Upload &amp; Schedule"}
                      </button>
                    </div>
                  </article>
                );
              })}
            </div>
          </section>
        );
      })}

      <YoutubeMetadataReview batchId={batchId} entries={entries} setEntries={setEntries} />

      {confirmWeek ? (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/50 px-4">
          <div className="w-full max-w-lg rounded-[28px] bg-white p-6 shadow-2xl">
            <p className="brand-kicker text-xs">Confirm upload</p>
            <h2 className="mt-2 text-2xl font-semibold">Upload and schedule {eligibleUploads.length} videos?</h2>
            <p className="mt-3 text-sm text-[color:var(--muted)]">
              Upload and schedule {eligibleUploads.length} videos to {batch?.name ?? "this weekly batch"}? {weekLabel} with
              persisted publish times will be used as-is.
            </p>
            <div className="mt-6 flex flex-wrap justify-end gap-3">
              <button
                disabled={busy}
                onClick={() => setConfirmWeek(false)}
                className="brand-secondary px-5 py-3 text-sm"
              >
                Cancel
              </button>
              <button
                disabled={busy}
                onClick={() => void uploadWeek()}
                className="brand-cta px-5 py-3 text-sm text-white"
              >
                Upload &amp; Schedule
              </button>
            </div>
          </div>
        </div>
      ) : null}
    </div>
  );
}
