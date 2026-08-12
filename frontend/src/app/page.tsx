import Link from "next/link";

export default function LandingPage() {
  return (
    <main className="relative flex min-h-screen items-center overflow-hidden px-6 py-10">
      <div className="absolute inset-0 bg-[radial-gradient(circle_at_top_left,rgba(255,138,120,0.16),transparent_30%),radial-gradient(circle_at_78%_18%,rgba(99,216,210,0.18),transparent_28%),radial-gradient(circle_at_bottom_right,rgba(185,165,248,0.16),transparent_30%)]" />
      <div className="absolute left-[8%] top-[12%] h-44 w-44 rounded-full bg-[rgba(247,167,195,0.18)] blur-3xl" />
      <div className="absolute right-[10%] top-[20%] h-56 w-56 rounded-full bg-[rgba(99,216,210,0.16)] blur-3xl" />

      <section className="relative mx-auto flex w-full max-w-6xl flex-col gap-10 rounded-[40px] border border-[rgba(116,132,170,0.16)] bg-[rgba(255,255,255,0.88)] px-6 py-10 shadow-[0_30px_120px_rgba(67,74,110,0.12)] backdrop-blur-2xl md:px-10 md:py-14">
        <div className="max-w-3xl space-y-6">
          <div className="flex items-center gap-3">
            <div className="flex h-12 w-12 items-center justify-center rounded-2xl brand-gradient text-sm font-semibold text-white shadow-[0_14px_30px_rgba(255,138,120,0.18)]">
              SR
            </div>
            <div className="space-y-0.5">
              <p className="brand-kicker text-[10px]">S-Realm Content Studio</p>
              <p className="text-sm font-medium text-[color:var(--muted)]">Creative Studio</p>
            </div>
          </div>

          <div className="space-y-4">
            <h1 className="max-w-2xl text-5xl font-semibold tracking-tight text-[color:var(--foreground)] md:text-7xl">
              Turn your stories into videos.
            </h1>
            <p className="max-w-xl text-base leading-7 text-[color:var(--muted)] md:text-lg">
              A dreamy, focused workspace for planning, voicing, and producing your next story.
            </p>
          </div>

          <div className="pt-2">
            <Link href="/dashboard" className="brand-cta px-6 py-3 text-sm font-medium text-white">
              Start Creating
            </Link>
          </div>
        </div>

        <div className="grid gap-4 md:grid-cols-3">
          <div className="rounded-[28px] border border-[rgba(116,132,170,0.16)] bg-[rgba(255,255,255,0.78)] px-5 py-4 text-sm text-[color:var(--muted)] shadow-[0_10px_28px_rgba(67,74,110,0.08)]">
            Upload background videos
          </div>
          <div className="rounded-[28px] border border-[rgba(116,132,170,0.16)] bg-[rgba(255,255,255,0.78)] px-5 py-4 text-sm text-[color:var(--muted)] shadow-[0_10px_28px_rgba(67,74,110,0.08)]">
            Draft story ideas
          </div>
          <div className="rounded-[28px] border border-[rgba(116,132,170,0.16)] bg-[rgba(255,255,255,0.78)] px-5 py-4 text-sm text-[color:var(--muted)] shadow-[0_10px_28px_rgba(67,74,110,0.08)]">
            Prepare future video outputs
          </div>
        </div>
      </section>
    </main>
  );
}
