"use client";

import { useEffect, useMemo, useState } from "react";
import { useRouter } from "next/navigation";
import { apiUrl, readErrorMessage, type SubtitleDisplayMode, type SubtitlePosition, type TransitionType, type TtsVoice } from "@/lib/content-studio-api";
import { TRANSITION_OPTIONS } from "@/lib/transition-catalog";
import { buildWeeklyBatchPayload } from "@/lib/weekly-batch-payload";

const DAYS = ["Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday"];
type DraftStory = { key: string; text: string; voiceOverride: string };
const story = (text = ""): DraftStory => ({ key: crypto.randomUUID(), text, voiceOverride: "" });

function mondayValue() {
  const date = new Date();
  const offset = (date.getDay() + 6) % 7;
  date.setDate(date.getDate() - offset);
  return date.toISOString().slice(0, 10);
}

export default function CreateWeeklyBatchPage() {
  const router = useRouter();
  const [name, setName] = useState("Weekly Production");
  const [weekStartDate, setWeekStartDate] = useState(mondayValue);
  const [stories, setStories] = useState<DraftStory[]>([story()]);
  const [bulk, setBulk] = useState("");
  const [voices, setVoices] = useState<TtsVoice[]>([]);
  const [defaultVoice, setDefaultVoice] = useState("");
  const [subtitleDisplayMode, setSubtitleDisplayMode] = useState<SubtitleDisplayMode>("SENTENCE");
  const [transitionType, setTransitionType] = useState<TransitionType>("CROSSFADE");
  const [transitionDurationSeconds, setTransitionDurationSeconds] = useState(0.4);
  const [fontFamily, setFontFamily] = useState("Arial");
  const [fontSize, setFontSize] = useState(48);
  const [textColor, setTextColor] = useState("#FFFFFF");
  const [outlineColor, setOutlineColor] = useState("#000000");
  const [outlineWidth, setOutlineWidth] = useState(2);
  const [subtitlePosition, setSubtitlePosition] = useState<SubtitlePosition>("BOTTOM");
  const [subtitleBold, setSubtitleBold] = useState(false);
  const [subtitleBackgroundEnabled, setSubtitleBackgroundEnabled] = useState(false);
  const [subtitleBackgroundColor, setSubtitleBackgroundColor] = useState("#000000");
  const [subtitleBackgroundOpacity, setSubtitleBackgroundOpacity] = useState(65);
  const [narrationVolume, setNarrationVolume] = useState(100);
  const [originalAudioVolume, setOriginalAudioVolume] = useState(15);
  const [muteOriginalAudio, setMuteOriginalAudio] = useState(false);
  const [dragged, setDragged] = useState<number | null>(null);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    fetch(apiUrl("/api/tts/voices"), { cache: "no-store" }).then(async response => {
      if (!response.ok) throw new Error(await readErrorMessage(response));
      return response.json() as Promise<TtsVoice[]>;
    }).then(value => { setVoices(value); setDefaultVoice(current => current || value[0]?.id || ""); })
      .catch(cause => setError(cause instanceof Error ? cause.message : "Unable to load voices"));
  }, []);

  const validStories = useMemo(() => stories.filter(item => item.text.trim()), [stories]);
  const patchStory = (index: number, patch: Partial<DraftStory>) => setStories(current => current.map((item, itemIndex) => itemIndex === index ? { ...item, ...patch } : item));
  const remove = (index: number) => setStories(current => current.filter((_, itemIndex) => itemIndex !== index));
  const parseBulk = () => {
    const parsed = bulk.split(/^\s*---STORY---\s*$/m).map(value => value.trim()).filter(Boolean);
    if (!parsed.length) { setError("Separate stories with a line containing ---STORY---."); return; }
    if (validStories.length + parsed.length > 21) { setError("A weekly batch can contain at most 21 stories."); return; }
    setStories(current => [...current.filter(item => item.text.trim()), ...parsed.map(value => story(value))]);
    setBulk(""); setError(null);
  };
  const dropAt = (target: number) => {
    if (dragged == null || dragged === target) return;
    setStories(current => { const next = [...current]; const [moved] = next.splice(dragged, 1); next.splice(target, 0, moved); return next; });
    setDragged(null);
  };
  const submit = async () => {
    if (!validStories.length || !defaultVoice) { setError("Add at least one story and choose a default voice."); return; }
    setSaving(true); setError(null);
    try {
      const payload = buildWeeklyBatchPayload({
        name, weekStartDate, defaultVoice,
        stories: validStories.map(item => ({ text: item.text.trim(), voiceOverride: item.voiceOverride || null })),
        subtitleDisplayMode, subtitleFontFamily: fontFamily, subtitleFontSize: fontSize,
        subtitleTextColor: textColor, subtitleOutlineColor: outlineColor, subtitleOutlineWidth: outlineWidth,
        subtitlePosition, subtitleBold, subtitleBackgroundEnabled,
        subtitleBackgroundColor, subtitleBackgroundOpacity,
        transitionType, transitionDurationSeconds, narrationVolumePercent: narrationVolume,
        originalAudioVolumePercent: originalAudioVolume, muteOriginalAudio,
      });
      const response = await fetch(apiUrl("/api/weekly-batches"), { method: "POST", headers: { "Content-Type": "application/json" }, body: JSON.stringify(payload) });
      if (!response.ok) throw new Error(await readErrorMessage(response));
      const created = await response.json() as { id: number };
      router.push(`/weekly-batches/${created.id}`);
    } catch (cause) { setError(cause instanceof Error ? cause.message : "Unable to create weekly batch"); }
    finally { setSaving(false); }
  };

  return <div className="space-y-6">
    <section className="brand-surface rounded-[32px] p-6 md:p-8">
      <p className="brand-kicker text-xs">Weekly Production</p>
      <h1 className="mt-2 text-3xl font-semibold">Prepare up to 21 videos</h1>
      <p className="mt-2 text-sm text-[color:var(--muted)]">Three production slots per day. Creating the plan will not start generation.</p>
      <div className="mt-6 grid gap-4 md:grid-cols-2">
        <label className="space-y-2 text-sm"><span>Batch name</span><input className="brand-input w-full px-4 py-3" value={name} onChange={event => setName(event.target.value)} /></label>
        <label className="space-y-2 text-sm"><span>Week start date</span><input type="date" className="brand-input w-full px-4 py-3" value={weekStartDate} onChange={event => setWeekStartDate(event.target.value)} /></label>
      </div>
    </section>

    <section className="brand-surface rounded-[32px] p-6">
      <div className="flex items-center justify-between"><div><p className="brand-kicker text-xs">Stories</p><h2 className="mt-1 text-xl font-semibold">Stories Added: {validStories.length} / 21</h2></div><button type="button" disabled={stories.length >= 21} onClick={() => setStories(current => [...current, story()])} className="brand-secondary px-4 py-2 text-sm">Add story</button></div>
      <div className="mt-5 space-y-3">{stories.map((item, index) => <article key={item.key} draggable onDragStart={() => setDragged(index)} onDragOver={event => event.preventDefault()} onDrop={() => dropAt(index)} className="brand-panel-soft rounded-2xl p-4">
        <div className="mb-3 flex items-center justify-between"><p className="text-sm font-semibold">{DAYS[Math.floor(index / 3)]} / Video {index % 3 + 1}</p><button type="button" onClick={() => remove(index)} className="text-xs text-rose-600">Delete</button></div>
        <textarea className="brand-input min-h-28 w-full px-3 py-2 text-sm" value={item.text} onChange={event => patchStory(index, { text: event.target.value })} placeholder="Paste or write one story..." />
        <label className="mt-3 block space-y-1 text-xs"><span>Voice override (optional)</span><select className="brand-input w-full px-3 py-2" value={item.voiceOverride} onChange={event => patchStory(index, { voiceOverride: event.target.value })}><option value="">Use default voice</option>{voices.map(voice => <option key={voice.id} value={voice.id}>{voice.displayName} · {voice.provider}</option>)}</select></label>
      </article>)}</div>
      <div className="mt-6 rounded-2xl border border-black/5 p-4"><p className="text-sm font-semibold">Bulk paste</p><p className="mt-1 text-xs text-[color:var(--muted)]">Use a line containing exactly <code>---STORY---</code> between stories. Ordinary paragraphs remain together.</p><textarea className="brand-input mt-3 min-h-36 w-full px-3 py-2 text-sm" value={bulk} onChange={event => setBulk(event.target.value)} placeholder={'---STORY---\nStory one...\n\n---STORY---\nStory two...'} /><button type="button" onClick={parseBulk} className="brand-secondary mt-3 px-4 py-2 text-sm">Parse stories</button></div>
    </section>

    <section className="brand-surface rounded-[32px] p-6"><p className="brand-kicker text-xs">Batch Defaults</p><div className="mt-5 grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
      <label className="space-y-2 text-sm"><span>Default Voice</span><select className="brand-input w-full px-3 py-2" value={defaultVoice} onChange={event => setDefaultVoice(event.target.value)}>{voices.map(voice => <option key={voice.id} value={voice.id}>{voice.displayName} · {voice.provider}</option>)}</select></label>
      <label className="space-y-2 text-sm"><span>Subtitle Mode</span><select className="brand-input w-full px-3 py-2" value={subtitleDisplayMode} onChange={event => setSubtitleDisplayMode(event.target.value as SubtitleDisplayMode)}><option value="SENTENCE">Sentence</option><option value="WORD_BY_WORD">Word by word</option></select></label>
      <label className="space-y-2 text-sm"><span>Font</span><select className="brand-input w-full px-3 py-2" value={fontFamily} onChange={event => setFontFamily(event.target.value)}>{["Arial","Verdana","Georgia","Times New Roman","Trebuchet MS","Segoe UI","Courier New"].map(font => <option key={font}>{font}</option>)}</select></label>
      <label className="space-y-2 text-sm"><span>Font size: {fontSize}</span><input type="range" min="24" max="96" value={fontSize} onChange={event => setFontSize(Number(event.target.value))} className="w-full" /></label>
      <label className="space-y-2 text-sm"><span>Text / outline colors</span><span className="flex gap-2"><input type="color" value={textColor} onChange={event => setTextColor(event.target.value.toUpperCase())} /><input type="color" value={outlineColor} onChange={event => setOutlineColor(event.target.value.toUpperCase())} /></span></label>
      <label className="space-y-2 text-sm"><span>Outline width: {outlineWidth.toFixed(1)}</span><input type="range" min="0" max="8" step="0.5" value={outlineWidth} onChange={event => setOutlineWidth(Number(event.target.value))} className="w-full" /></label>
      <label className="space-y-2 text-sm"><span>Subtitle position</span><select className="brand-input w-full px-3 py-2" value={subtitlePosition} onChange={event => setSubtitlePosition(event.target.value as SubtitlePosition)}><option value="BOTTOM">Bottom</option><option value="CENTER">Center</option><option value="TOP">Top</option></select></label>
      <label className="flex items-center gap-2 text-sm"><input type="checkbox" checked={subtitleBold} onChange={event => setSubtitleBold(event.target.checked)} />Bold subtitles</label>
      <label className="flex items-center gap-2 text-sm"><input type="checkbox" checked={subtitleBackgroundEnabled} onChange={event => setSubtitleBackgroundEnabled(event.target.checked)} />Subtitle background</label>
      {subtitleBackgroundEnabled ? <><label className="space-y-2 text-sm"><span>Background color</span><input type="color" value={subtitleBackgroundColor} onChange={event => setSubtitleBackgroundColor(event.target.value.toUpperCase())} /></label><label className="space-y-2 text-sm"><span>Background opacity: {subtitleBackgroundOpacity}%</span><input type="range" min="0" max="100" value={subtitleBackgroundOpacity} onChange={event => setSubtitleBackgroundOpacity(Number(event.target.value))} className="w-full" /></label></> : null}
      <label className="space-y-2 text-sm"><span>Transition</span><select className="brand-input w-full px-3 py-2" value={transitionType} onChange={event => setTransitionType(event.target.value as TransitionType)}>{TRANSITION_OPTIONS.map(option => <option key={option.value} value={option.value}>{option.label}</option>)}</select></label>
      <label className="space-y-2 text-sm"><span>Transition duration: {transitionDurationSeconds.toFixed(1)}s</span><input type="range" min="0.2" max="1.5" step="0.1" disabled={transitionType === "NONE"} value={transitionDurationSeconds} onChange={event => setTransitionDurationSeconds(Number(event.target.value))} className="w-full disabled:opacity-50" /></label>
      <label className="space-y-2 text-sm"><span>Narration: {narrationVolume}%</span><input type="range" min="0" max="150" value={narrationVolume} onChange={event => setNarrationVolume(Number(event.target.value))} className="w-full" /></label>
      <label className="space-y-2 text-sm"><span>Original audio: {originalAudioVolume}%</span><input type="range" min="0" max="100" value={originalAudioVolume} onChange={event => setOriginalAudioVolume(Number(event.target.value))} className="w-full" /></label>
      <label className="flex items-center gap-2 text-sm"><input type="checkbox" checked={muteOriginalAudio} onChange={event => setMuteOriginalAudio(event.target.checked)} />Mute original video audio</label>
    </div></section>
    {error ? <p className="rounded-2xl bg-rose-50 p-4 text-sm text-rose-700">{error}</p> : null}
    <div className="flex justify-end"><button type="button" disabled={saving || !validStories.length || validStories.length > 21} onClick={() => void submit()} className="brand-cta px-6 py-3 text-sm text-white disabled:opacity-50">{saving ? "Creating..." : "Create Batch Plan"}</button></div>
  </div>;
}
