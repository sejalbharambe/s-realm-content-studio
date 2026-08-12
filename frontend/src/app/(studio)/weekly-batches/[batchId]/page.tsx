"use client";

import Link from "next/link";
import { useParams } from "next/navigation";
import { useCallback, useEffect, useState } from "react";
import { apiUrl, readErrorMessage, type WeeklyBatch, type WeeklyBatchItem, type WeeklyBatchItemStatus } from "@/lib/content-studio-api";

const DAYS = ["Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday"];
const labels: Record<WeeklyBatchItemStatus, string> = { QUEUED: "Queued", GENERATING_VOICE: "Generating narration...", PREPARING_BACKGROUNDS: "Preparing backgrounds...", GENERATING_SUBTITLES: "Generating subtitles...", RENDERING: "Rendering...", COMPLETED: "Completed", FAILED: "Failed", CANCELLED: "Cancelled" };

export default function WeeklyBatchDetailPage() {
  const params = useParams<{ batchId: string }>();
  const batchId = Number(params.batchId);
  const [batch, setBatch] = useState<WeeklyBatch | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [acting, setActing] = useState(false);
  const load = useCallback(async () => { const response = await fetch(apiUrl(`/api/weekly-batches/${batchId}`), { cache: "no-store" }); if (!response.ok) throw new Error(await readErrorMessage(response)); setBatch(await response.json() as WeeklyBatch); }, [batchId]);
  useEffect(() => { void load().catch(cause => setError(cause instanceof Error ? cause.message : "Unable to load batch")); }, [load]);
  useEffect(() => { if (batch?.status !== "PROCESSING") return; const timer = window.setInterval(() => void load().catch(() => undefined), 4000); return () => window.clearInterval(timer); }, [batch?.status, load]);
  const action = async (path: string) => { setActing(true); setError(null); try { const response = await fetch(apiUrl(path), { method: "POST" }); if (!response.ok) throw new Error(await readErrorMessage(response)); setBatch(await response.json() as WeeklyBatch); } catch (cause) { setError(cause instanceof Error ? cause.message : "Unable to update batch"); } finally { setActing(false); } };
  if (!batch) return <div className="brand-surface rounded-[28px] p-6">{error || "Loading weekly batch..."}</div>;
  const active = batch.items.find(item => !["QUEUED","COMPLETED","FAILED","CANCELLED"].includes(item.status));
  return <div className="space-y-6">
    <section className="brand-surface rounded-[32px] p-6 md:p-8"><div className="flex flex-wrap items-start justify-between gap-4"><div><p className="brand-kicker text-xs">Week of {new Date(`${batch.weekStartDate}T00:00:00`).toLocaleDateString()}</p><h1 className="mt-2 text-3xl font-semibold">{batch.name}</h1><p className="mt-2 text-sm text-[color:var(--muted)]">{batch.completedProjects} / {batch.totalProjects} complete · {batch.totalProjects} / 21 planned</p></div><span className="brand-chip rounded-full px-4 py-2 text-sm">{batch.status}</span></div>
      <div className="mt-6 grid grid-cols-2 gap-3 md:grid-cols-5">{[["Completed",batch.completedProjects],["Processing",batch.processingProjects],["Queued",batch.queuedProjects],["Failed",batch.failedProjects],["Cancelled",batch.cancelledProjects]].map(([label,value]) => <div key={label} className="brand-panel-soft rounded-2xl p-3"><p className="text-xs text-[color:var(--muted)]">{label}</p><p className="mt-1 text-2xl font-semibold">{value}</p></div>)}</div>
      {active ? <p className="mt-5 rounded-2xl bg-cyan-50 p-4 text-sm">Video {active.sequenceOrder}: {labels[active.status]}</p> : null}
      <div className="mt-6 flex flex-wrap gap-3">{batch.status === "READY" || (batch.queuedProjects > 0 && batch.status !== "PROCESSING") ? <button disabled={acting} onClick={() => void action(`/api/weekly-batches/${batch.id}/start`)} className="brand-cta px-5 py-3 text-sm text-white">Start Weekly Generation</button> : null}{batch.failedProjects > 0 && batch.status !== "PROCESSING" ? <button disabled={acting} onClick={() => void action(`/api/weekly-batches/${batch.id}/retry-failed`)} className="brand-secondary px-5 py-3 text-sm">Retry All Failed</button> : null}{batch.status === "PROCESSING" ? <button disabled={acting} onClick={() => void action(`/api/weekly-batches/${batch.id}/cancel`)} className="brand-secondary px-5 py-3 text-sm">Cancel Batch</button> : null}{batch.status === "COMPLETED" ? <Link href={`/weekly-batches/${batch.id}/publishing`} className="brand-cta px-5 py-3 text-sm text-white">Prepare YouTube Schedule</Link> : null}</div>
    </section>
    {error ? <p className="rounded-2xl bg-rose-50 p-4 text-sm text-rose-700">{error}</p> : null}
    {DAYS.map((day, dayIndex) => <section key={day} className="brand-surface rounded-[28px] p-5"><h2 className="text-sm font-semibold uppercase tracking-[0.24em]">{day}</h2><div className="mt-4 grid gap-3 md:grid-cols-3">{[1,2,3].map(slot => { const item = batch.items.find(value => value.productionDay === dayIndex + 1 && value.dailySlot === slot); return <Slot key={slot} item={item} slot={slot} batchId={batch.id} acting={acting} retry={action} />; })}</div></section>)}
  </div>;
}

function Slot({ item, slot, batchId, acting, retry }: { item?: WeeklyBatchItem; slot: number; batchId: number; acting: boolean; retry: (path: string) => Promise<void> }) {
  if (!item) return <div className="rounded-2xl border border-dashed border-black/10 p-4 text-sm text-[color:var(--muted)]">Video {slot}<p className="mt-2">No story assigned</p></div>;
  return <article className="brand-panel-soft rounded-2xl p-4"><div className="flex justify-between gap-2"><p className="font-semibold">Video {slot}</p><span className="text-xs text-[color:var(--muted)]">{labels[item.status]}</span></div><p className="mt-3 line-clamp-3 text-sm">{item.storyText}</p><p className="mt-2 text-xs text-[color:var(--muted)]">Voice: {item.selectedVoice}</p>{item.failureReason ? <p className="mt-3 text-xs text-rose-700">{item.failureReason}</p> : null}<div className="mt-4 flex flex-wrap gap-2">{item.generatedVideoId ? <><Link href={`/generated-videos/${item.generatedVideoId}`} className="brand-secondary px-3 py-2 text-xs">View</Link><a href={apiUrl(`/api/generated-videos/${item.generatedVideoId}/download`)} className="brand-secondary px-3 py-2 text-xs">Download</a></> : null}{item.status === "FAILED" ? <button disabled={acting} onClick={() => void retry(`/api/weekly-batches/${batchId}/items/${item.id}/retry`)} className="brand-secondary px-3 py-2 text-xs">Retry</button> : null}</div></article>;
}
