"use client";

import type { TransitionType } from "@/lib/content-studio-api";
import { TRANSITION_OPTIONS, transitionName } from "@/lib/transition-catalog";

export { transitionName };

type Props = {
  value: TransitionType;
  duration: number;
  maxDuration: number;
  onChange: (value: TransitionType) => void;
  onDurationChange: (value: number) => void;
};

export function TransitionSelector({ value, duration, maxDuration, onChange, onDurationChange }: Props) {
  const animation = value.toLowerCase().replaceAll("_", "-");
  return (
    <section className="brand-panel-soft rounded-[28px] p-5">
      <div className="mb-4 flex flex-wrap items-end justify-between gap-4">
        <div><p className="brand-kicker text-xs">Transition</p><h2 className="mt-1 text-xl font-semibold text-[color:var(--foreground)]">Scene change style</h2></div>
        <label className="flex items-center gap-3 text-sm"><span>Duration</span><input aria-label="Transition Duration" type="number" min="0.2" max={maxDuration} step="0.1" disabled={value === "NONE"} value={duration} onChange={event => { const next = event.currentTarget.valueAsNumber; if (Number.isFinite(next)) onDurationChange(next); }} className="brand-input w-24 px-3 py-2 disabled:opacity-50" /><span>s</span></label>
      </div>
      <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-5">
        {TRANSITION_OPTIONS.map(option => <button key={option.value} type="button" onClick={() => onChange(option.value)} className={["rounded-[18px] border p-3 text-left transition", value === option.value ? "border-[color:var(--accent-coral)] bg-white shadow-sm" : "border-[rgba(116,132,170,0.16)] bg-white/70"].join(" ")}><span className="block text-sm font-semibold text-[color:var(--foreground)]">{option.label}</span><span className="mt-1 block text-xs text-[color:var(--muted)]">{option.description}</span></button>)}
      </div>
      <div className="mt-5">
        <p className="mb-2 text-xs text-[color:var(--muted)]">Approximate browser preview</p>
        <div className="transition-demo relative aspect-[16/5] overflow-hidden rounded-[20px] bg-[#17384a]">
          <div className="absolute inset-0 grid place-items-center bg-[linear-gradient(135deg,#16384b,#4f8792)] text-sm font-semibold text-white">Scene A</div>
          {value === "FADE" ? <div className="transition-fade-black absolute inset-0 bg-black" /> : null}
          <div key={`${value}-${duration}`} className={`transition-next transition-${animation} absolute inset-0 grid place-items-center bg-[linear-gradient(135deg,#f28b7e,#f6c59f)] text-sm font-semibold text-white`}>Scene B</div>
        </div>
      </div>
    </section>
  );
}
