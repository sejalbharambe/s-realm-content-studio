import { EmptyState } from "@/components/empty-state";

export default function StoriesPage() {
  return (
    <div className="space-y-6">
      <section className="space-y-2">
        <p className="text-xs uppercase tracking-[0.34em] text-emerald-200/70">Stories</p>
        <h1 className="text-3xl font-semibold tracking-tight text-white">Story library</h1>
      </section>

      <section className="rounded-[32px] border border-white/10 bg-white/5 px-6 py-6 shadow-[0_24px_80px_rgba(0,0,0,0.18)] backdrop-blur-xl md:px-8 md:py-8">
        <div className="space-y-5 overflow-x-auto">
          <div className="min-w-[760px] grid grid-cols-[1.2fr_2fr_1fr_1fr_1fr] gap-3 text-xs uppercase tracking-[0.24em] text-slate-500">
            <span>Title</span>
            <span>Story text</span>
            <span>Created</span>
            <span>Status</span>
            <span>Action</span>
          </div>
          <div className="min-w-[760px] rounded-[24px] border border-dashed border-white/10 bg-[rgba(7,12,21,0.35)] px-4 py-4">
            <div className="grid grid-cols-[1.2fr_2fr_1fr_1fr_1fr] items-center gap-3">
              <div className="h-4 rounded-full bg-white/6" />
              <div className="h-4 rounded-full bg-white/6" />
              <div className="h-4 rounded-full bg-white/6" />
              <div className="h-8 rounded-full border border-white/10" />
              <div className="h-8 rounded-full border border-white/10" />
            </div>
          </div>
        </div>

        <div className="pt-5">
          <EmptyState title="No stories yet." />
        </div>
      </section>
    </div>
  );
}
