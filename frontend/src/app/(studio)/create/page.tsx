import Link from "next/link";

export default function CreatePage() {
  return (
    <div className="space-y-6">
      <section className="space-y-2">
        <p className="brand-kicker text-xs">Create</p>
        <h1 className="text-3xl font-semibold tracking-tight text-[color:var(--foreground)]">
          Generate YouTube Video
        </h1>
      </section>

      <section className="brand-surface rounded-[32px] px-6 py-6 md:px-8 md:py-8">
        <div className="flex flex-wrap gap-3">
          <Link href="/create/youtube" className="brand-cta px-5 py-3 text-sm font-medium text-white">Generate YouTube Video</Link>
          <Link href="/create/weekly-batch" className="brand-secondary px-5 py-3 text-sm font-medium">Create Weekly Batch</Link>
        </div>
      </section>
    </div>
  );
}
