"use client";

import { useEffect, useMemo, useState } from "react";
import {
  apiUrl,
  readErrorMessage,
  type SubtitleDisplayMode,
  type SubtitleFont,
  type SubtitlePosition,
  type SubtitleStyleSettings,
} from "@/lib/content-studio-api";

type Props = { projectId: number; initial: SubtitleStyleSettings; sampleText: string };

function rgba(hex: string, opacity: number) {
  const value = Number.parseInt(hex.slice(1), 16);
  return `rgba(${(value >> 16) & 255}, ${(value >> 8) & 255}, ${value & 255}, ${opacity / 100})`;
}

function previewWords(text: string) {
  const words: string[] = [];
  let leading = "";
  for (const token of text.trim().split(/\s+/).filter(Boolean)) {
    if (/[\p{L}\p{N}]/u.test(token)) {
      words.push(`${leading}${token}`);
      leading = "";
    } else if (words.length === 0) {
      leading += token;
    } else {
      words[words.length - 1] += token;
    }
  }
  return words.length ? words : ["Preview"];
}

export function SubtitleStyleEditor({ projectId, initial, sampleText }: Props) {
  const [saved, setSaved] = useState(initial);
  const [draft, setDraft] = useState(initial);
  const [fonts, setFonts] = useState<SubtitleFont[]>([]);
  const [saving, setSaving] = useState(false);
  const [message, setMessage] = useState<string | null>(null);
  const [previewWordIndex, setPreviewWordIndex] = useState(0);

  useEffect(() => { setSaved(initial); setDraft(initial); }, [initial]);
  useEffect(() => {
    let active = true;
    fetch(apiUrl("/api/subtitle-styles/fonts"), { cache: "no-store" })
      .then(async response => {
        if (!response.ok) throw new Error(await readErrorMessage(response));
        return response.json() as Promise<SubtitleFont[]>;
      })
      .then(value => { if (active) setFonts(value); })
      .catch(() => { if (active) setFonts([]); });
    return () => { active = false; };
  }, []);

  const words = useMemo(() => previewWords(sampleText), [sampleText]);
  useEffect(() => {
    setPreviewWordIndex(0);
    if (draft.displayMode !== "WORD_BY_WORD" || words.length < 2) return;
    const timer = window.setInterval(
      () => setPreviewWordIndex(current => (current + 1) % words.length),
      650,
    );
    return () => window.clearInterval(timer);
  }, [draft.displayMode, words]);

  const dirty = JSON.stringify(saved) !== JSON.stringify(draft);
  const previewStyle = useMemo(() => ({
    fontFamily: `"${draft.fontFamily}", sans-serif`,
    fontSize: `${Math.max(16, draft.fontSize * 0.55)}px`,
    color: draft.textColor,
    fontWeight: draft.bold ? 700 : 400,
    WebkitTextStroke: `${Math.max(0, draft.outlineWidth * 0.55)}px ${draft.outlineColor}`,
    paintOrder: "stroke fill" as const,
    backgroundColor: draft.backgroundEnabled ? rgba(draft.backgroundColor, draft.backgroundOpacity) : "transparent",
  }), [draft]);

  const save = async () => {
    setSaving(true); setMessage(null);
    try {
      const response = await fetch(apiUrl(`/api/projects/${projectId}/subtitle-style`), {
        method: "PUT", headers: { "Content-Type": "application/json" }, body: JSON.stringify(draft),
      });
      if (!response.ok) throw new Error(await readErrorMessage(response));
      const persisted = (await response.json()) as SubtitleStyleSettings;
      setSaved(persisted); setDraft(persisted); setMessage("Subtitle style saved.");
    } catch (cause) {
      setMessage(cause instanceof Error ? cause.message : "Unable to save subtitle style");
    } finally { setSaving(false); }
  };

  const patch = <K extends keyof SubtitleStyleSettings>(key: K, value: SubtitleStyleSettings[K]) =>
    setDraft(current => ({ ...current, [key]: value }));

  return (
    <section className="brand-panel-soft rounded-[28px] p-5">
      <div className="mb-5 flex flex-wrap items-center justify-between gap-3">
        <div><p className="brand-kicker text-xs">Subtitle Style</p><h2 className="mt-1 text-xl font-semibold text-[color:var(--foreground)]">Caption appearance</h2></div>
        <span className="text-xs text-[color:var(--muted)]">{dirty ? "Previewing unsaved changes" : "Saved style"}</span>
      </div>

      <div className="grid gap-5 xl:grid-cols-[0.9fr_1.1fr]">
        <div className="grid gap-4 sm:grid-cols-2">
          <fieldset className="space-y-2 sm:col-span-2">
            <legend className="text-sm">Caption Mode</legend>
            <div className="grid grid-cols-2 gap-2 rounded-2xl bg-black/5 p-1">
              {([[
                "SENTENCE", "Sentence",
              ], [
                "WORD_BY_WORD", "Word by word",
              ]] as const).map(([value, label]) => (
                <button
                  key={value}
                  type="button"
                  onClick={() => patch("displayMode", value as SubtitleDisplayMode)}
                  className={`rounded-xl px-3 py-2 text-sm transition ${draft.displayMode === value ? "bg-white font-semibold shadow-sm" : "text-[color:var(--muted)] hover:bg-white/60"}`}
                >
                  {label}
                </button>
              ))}
            </div>
          </fieldset>
          <label className="space-y-2 text-sm"><span>Font</span><select value={draft.fontFamily} onChange={event => patch("fontFamily", event.target.value)} className="brand-input w-full px-3 py-2">
            {(fonts.length ? fonts : [{ name: draft.fontFamily, available: true }]).map(font => <option key={font.name} value={font.name}>{font.name}{font.available ? "" : " (fallback at render)"}</option>)}
          </select></label>
          <label className="space-y-2 text-sm"><span className="flex justify-between"><span>Size</span><span>{draft.fontSize}</span></span><input type="range" min="24" max="96" value={draft.fontSize} onChange={event => patch("fontSize", Number(event.target.value))} className="w-full" /></label>
          <label className="space-y-2 text-sm"><span>Text Color</span><input type="color" value={draft.textColor} onChange={event => patch("textColor", event.target.value.toUpperCase())} className="h-10 w-full" /></label>
          <label className="space-y-2 text-sm"><span>Outline Color</span><input type="color" value={draft.outlineColor} onChange={event => patch("outlineColor", event.target.value.toUpperCase())} className="h-10 w-full" /></label>
          <label className="space-y-2 text-sm"><span className="flex justify-between"><span>Outline Width</span><span>{draft.outlineWidth.toFixed(1)}</span></span><input type="range" min="0" max="8" step="0.5" value={draft.outlineWidth} onChange={event => patch("outlineWidth", Number(event.target.value))} className="w-full" /></label>
          <label className="space-y-2 text-sm"><span>Position</span><select value={draft.position} onChange={event => patch("position", event.target.value as SubtitlePosition)} className="brand-input w-full px-3 py-2"><option value="BOTTOM">Bottom</option><option value="CENTER">Center</option><option value="TOP">Top</option></select></label>
          <label className="flex items-center gap-2 text-sm"><input type="checkbox" checked={draft.bold} onChange={event => patch("bold", event.target.checked)} />Bold</label>
          <label className="flex items-center gap-2 text-sm"><input type="checkbox" checked={draft.backgroundEnabled} onChange={event => patch("backgroundEnabled", event.target.checked)} />Background</label>
          {draft.backgroundEnabled ? <><label className="space-y-2 text-sm"><span>Background Color</span><input type="color" value={draft.backgroundColor} onChange={event => patch("backgroundColor", event.target.value.toUpperCase())} className="h-10 w-full" /></label><label className="space-y-2 text-sm"><span className="flex justify-between"><span>Opacity</span><span>{draft.backgroundOpacity}%</span></span><input type="range" min="0" max="100" value={draft.backgroundOpacity} onChange={event => patch("backgroundOpacity", Number(event.target.value))} className="w-full" /></label></> : null}
        </div>

        <div className={[
          "relative flex aspect-video overflow-hidden rounded-[22px] bg-[radial-gradient(circle_at_65%_30%,#577c8b,#162d3b_48%,#09131d)] p-[7%]",
          draft.position === "TOP" ? "items-start" : draft.position === "CENTER" ? "items-center" : "items-end",
        ].join(" ")}>
          <div className="mx-auto max-w-[86%] break-words rounded px-3 py-1 text-center leading-[1.25]" style={previewStyle}>
            {draft.displayMode === "WORD_BY_WORD"
              ? words[previewWordIndex % words.length]
              : sampleText || "Your subtitle style appears here."}
          </div>
        </div>
      </div>
      <div className="mt-5 flex flex-wrap items-center gap-3">
        <button type="button" onClick={() => void save()} disabled={!dirty || saving} className="brand-cta px-4 py-2 text-sm text-white disabled:opacity-50">{saving ? "Saving..." : "Save Style"}</button>
        <button type="button" onClick={() => { setDraft(saved); setMessage(null); }} disabled={!dirty || saving} className="brand-secondary px-4 py-2 text-sm disabled:opacity-50">Reset</button>
        {message ? <span className="text-sm text-[color:var(--muted)]">{message}</span> : null}
      </div>
    </section>
  );
}
