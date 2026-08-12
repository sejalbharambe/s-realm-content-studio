"use client";

import Link from "next/link";
import { useEffect, useState } from "react";

import { EmptyState } from "@/components/empty-state";
import { apiUrl, readErrorMessage, type VideoAsset, type WeeklyBatch } from "@/lib/content-studio-api";

type OverviewItem = {
  label: string;
  value: number;
};

export default function DashboardPage() {
  const [uploadedVideos, setUploadedVideos] = useState<VideoAsset[]>([]);
  const [weeklyBatch, setWeeklyBatch] = useState<WeeklyBatch | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    const load = async () => {
      setLoading(true);
      setError(null);

      try {
        const [response, batchesResponse] = await Promise.all([
          fetch(apiUrl("/api/assets"), { cache: "no-store" }),
          fetch(apiUrl("/api/weekly-batches"), { cache: "no-store" }),
        ]);
        if (!response.ok || !batchesResponse.ok) {
          throw new Error(await readErrorMessage(!response.ok ? response : batchesResponse));
        }

        setUploadedVideos((await response.json()) as VideoAsset[]);
        const batches = (await batchesResponse.json()) as WeeklyBatch[];
        setWeeklyBatch(batches[0] ?? null);
      } catch (fetchError) {
        const message = fetchError instanceof Error ? fetchError.message : "Unable to load dashboard";
        setError(message);
      } finally {
        setLoading(false);
      }
    };

    void load();
  }, []);

  const overview: OverviewItem[] = [
    { label: "Stories", value: 0 },
    { label: "Uploaded Videos", value: uploadedVideos.length },
    { label: "Generated Videos", value: 0 },
    { label: "Published Videos", value: 0 },
  ];

  return (
    <div className="space-y-6">
      <section className="brand-surface rounded-[32px] px-6 py-6 md:px-8 md:py-8">
        <div className="flex flex-col gap-5">
          <div className="space-y-2">
            <p className="brand-kicker text-xs">
              S-Realm Content Studio
            </p>
            <h1 className="text-3xl font-semibold tracking-tight text-[color:var(--foreground)] md:text-4xl">
              Welcome back
            </h1>
          </div>

          <div className="flex flex-wrap items-center gap-3">
            <Link
              href="/create"
              className="brand-cta px-5 py-3 text-sm font-medium text-white"
            >
              Generate YouTube Video
            </Link>
            <Link
              href="/uploaded-videos"
              className="brand-secondary px-5 py-3 text-sm font-medium"
            >
              Uploaded Videos
            </Link>
          </div>
        </div>
      </section>

      <section className="grid gap-3 md:grid-cols-2 xl:grid-cols-4">
        {overview.map((item) => (
          <div
            key={item.label}
            className="brand-surface rounded-[24px] px-5 py-4"
          >
            <p className="text-xs uppercase tracking-[0.28em] text-[color:var(--muted)]">{item.label}</p>
            <p className="mt-3 text-3xl font-semibold tracking-tight text-[color:var(--foreground)]">
              {item.value}
            </p>
          </div>
        ))}
      </section>

      <section className="brand-surface rounded-[28px] p-6">
        <p className="brand-kicker text-xs">This Week</p>
        {weeklyBatch ? <div className="mt-3 flex flex-wrap items-center justify-between gap-4"><div><p className="text-2xl font-semibold">{weeklyBatch.completedProjects} / {weeklyBatch.totalProjects} videos ready</p><p className="mt-1 text-sm text-[color:var(--muted)]">{weeklyBatch.name} · {weeklyBatch.status}</p></div><Link href={`/weekly-batches/${weeklyBatch.id}`} className="brand-secondary px-4 py-2 text-sm">Open Weekly Batch</Link></div> : <div className="mt-3 flex flex-wrap items-center justify-between gap-4"><p className="text-sm text-[color:var(--muted)]">No weekly batch yet</p><Link href="/create/weekly-batch" className="brand-secondary px-4 py-2 text-sm">Create Weekly Batch</Link></div>}
      </section>

      <section className="space-y-3">
        <div className="flex items-center justify-between">
          <h2 className="text-sm uppercase tracking-[0.28em] text-[color:var(--muted)]">
            Recent Generated Videos
          </h2>
          <p className="text-sm text-[color:var(--muted)]">{loading ? "Loading" : "No items"}</p>
        </div>

        {error ? (
          <div className="brand-surface rounded-[28px] px-6 py-5 text-sm text-[color:var(--muted)]">
            {error}
          </div>
        ) : (
          <EmptyState title="No generated videos yet." />
        )}
      </section>
    </div>
  );
}
