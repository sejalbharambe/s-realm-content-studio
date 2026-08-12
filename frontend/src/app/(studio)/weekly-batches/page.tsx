"use client";

import Link from "next/link";
import { useEffect, useState } from "react";
import { apiUrl, readErrorMessage, type WeeklyBatch } from "@/lib/content-studio-api";

export default function WeeklyBatchesPage() {
  const [batches, setBatches] = useState<WeeklyBatch[]>([]);
  const [error, setError] = useState<string | null>(null);
  useEffect(() => { fetch(apiUrl("/api/weekly-batches"), { cache: "no-store" }).then(async response => { if (!response.ok) throw new Error(await readErrorMessage(response)); return response.json() as Promise<WeeklyBatch[]>; }).then(setBatches).catch(cause => setError(cause instanceof Error ? cause.message : "Unable to load weekly batches")); }, []);
  return <div className="space-y-6">
    <section className="brand-surface flex flex-wrap items-center justify-between gap-4 rounded-[32px] p-6 md:p-8"><div><p className="brand-kicker text-xs">Weekly Production</p><h1 className="mt-2 text-3xl font-semibold">Weekly Batches</h1></div><Link href="/create/weekly-batch" className="brand-cta px-5 py-3 text-sm text-white">Create Weekly Batch</Link></section>
    {error ? <p className="rounded-2xl bg-rose-50 p-4 text-sm text-rose-700">{error}</p> : null}
    <section className="grid gap-4 md:grid-cols-2">{batches.map(batch => <Link key={batch.id} href={`/weekly-batches/${batch.id}`} className="brand-surface rounded-[28px] p-5 transition hover:-translate-y-0.5"><div className="flex justify-between gap-3"><div><p className="text-xs uppercase tracking-[0.24em] text-[color:var(--muted)]">Week of {new Date(`${batch.weekStartDate}T00:00:00`).toLocaleDateString()}</p><h2 className="mt-2 text-xl font-semibold">{batch.name}</h2></div><span className="brand-chip rounded-full px-3 py-1 text-xs">{batch.status}</span></div><p className="mt-5 text-3xl font-semibold">{batch.completedProjects} / {batch.totalProjects}</p><p className="mt-1 text-sm text-[color:var(--muted)]">videos ready · capacity {batch.totalProjects} / 21</p></Link>)}</section>
    {!batches.length && !error ? <div className="brand-surface rounded-[28px] p-8 text-center"><p>No weekly batch yet.</p><Link href="/create/weekly-batch" className="brand-secondary mt-4 inline-block px-4 py-2 text-sm">Create Weekly Batch</Link></div> : null}
  </div>;
}
