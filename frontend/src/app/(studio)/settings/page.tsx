"use client";

import { useEffect, useMemo, useState } from "react";
import { YoutubeSettings } from "@/components/youtube-settings";

import {
  apiUrl,
  formatDimensions,
  formatDuration,
  readErrorMessage,
  type BrandSettings,
  type VideoAsset,
} from "@/lib/content-studio-api";

export default function SettingsPage() {
  const [assets, setAssets] = useState<VideoAsset[]>([]);
  const [brandSettings, setBrandSettings] = useState<BrandSettings | null>(null);
  const [selectedOutroId, setSelectedOutroId] = useState<string>("");
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    let active = true;

    async function loadData() {
      setLoading(true);
      setError(null);

      try {
        const [assetsResponse, brandResponse] = await Promise.all([
          fetch(apiUrl("/api/assets"), { cache: "no-store" }),
          fetch(apiUrl("/api/brand-settings"), { cache: "no-store" }),
        ]);

        if (!assetsResponse.ok) {
          throw new Error(await readErrorMessage(assetsResponse));
        }
        if (!brandResponse.ok) {
          throw new Error(await readErrorMessage(brandResponse));
        }

        const loadedAssets = (await assetsResponse.json()) as VideoAsset[];
        const loadedBrandSettings = (await brandResponse.json()) as BrandSettings;

        if (active) {
          setAssets(loadedAssets);
          setBrandSettings(loadedBrandSettings);
          setSelectedOutroId(loadedBrandSettings.outroAsset ? String(loadedBrandSettings.outroAsset.id) : "");
        }
      } catch (fetchError) {
        if (active) {
          setError(fetchError instanceof Error ? fetchError.message : "Unable to load branding settings");
        }
      } finally {
        if (active) {
          setLoading(false);
        }
      }
    }

    void loadData();

    return () => {
      active = false;
    };
  }, []);

  const selectedAsset = useMemo(
    () => assets.find((asset) => String(asset.id) === selectedOutroId) ?? null,
    [assets, selectedOutroId],
  );

  const handleSave = async () => {
    setSaving(true);
    setError(null);

    try {
      const response = await fetch(apiUrl("/api/brand-settings"), {
        method: "PUT",
        headers: {
          "Content-Type": "application/json",
        },
        body: JSON.stringify({
          outroAssetId: selectedOutroId ? Number(selectedOutroId) : null,
        }),
      });

      if (!response.ok) {
        throw new Error(await readErrorMessage(response));
      }

      const saved = (await response.json()) as BrandSettings;
      setBrandSettings(saved);
      setSelectedOutroId(saved.outroAsset ? String(saved.outroAsset.id) : "");
    } catch (saveError) {
      setError(saveError instanceof Error ? saveError.message : "Unable to save branding settings");
    } finally {
      setSaving(false);
    }
  };

  const handleClear = async () => {
    setSaving(true);
    setError(null);

    try {
      const response = await fetch(apiUrl("/api/brand-settings/outro"), {
        method: "DELETE",
      });

      if (!response.ok) {
        throw new Error(await readErrorMessage(response));
      }

      const saved = (await response.json()) as BrandSettings;
      setBrandSettings(saved);
      setSelectedOutroId("");
    } catch (clearError) {
      setError(clearError instanceof Error ? clearError.message : "Unable to clear the outro");
    } finally {
      setSaving(false);
    }
  };

  return (
    <div className="space-y-6">
      <section className="space-y-2">
        <p className="text-xs uppercase tracking-[0.34em] text-emerald-200/70">Settings</p>
        <h1 className="text-3xl font-semibold tracking-tight text-white">Studio preferences</h1>
      </section>

      {error ? (
        <div className="rounded-[22px] border border-rose-500/20 bg-rose-500/10 px-4 py-3 text-sm text-rose-100">
          {error}
        </div>
      ) : null}

      <YoutubeSettings />

      <section className="rounded-[32px] border border-white/10 bg-white/5 px-6 py-6 shadow-[0_24px_80px_rgba(0,0,0,0.18)] backdrop-blur-xl md:px-8 md:py-8">
        <div className="flex flex-col gap-5">
          <div className="space-y-1">
            <p className="text-xs uppercase tracking-[0.28em] text-slate-400">Branding</p>
            <h2 className="text-xl font-semibold text-white">S-Realm Visuals outro</h2>
            <p className="text-sm text-slate-400">
              Choose one uploaded video to append after rendered stories.
            </p>
          </div>

          {loading ? (
            <div className="rounded-[24px] border border-white/10 bg-white/5 px-6 py-8 text-sm text-slate-400">
              Loading branding settings...
            </div>
          ) : (
            <div className="grid gap-4 lg:grid-cols-[0.9fr_1.1fr]">
              <article className="rounded-[28px] border border-white/10 bg-[rgba(7,12,21,0.45)] p-5">
                <div className="space-y-3">
                  <p className="text-xs uppercase tracking-[0.28em] text-slate-400">Current outro</p>
                  {brandSettings?.outroAsset ? (
                    <div className="space-y-2">
                      <video
                        controls
                        preload="metadata"
                        src={apiUrl(brandSettings.outroAsset.previewUrl)}
                        className="aspect-video w-full rounded-[18px] bg-black object-cover"
                      />
                      <p className="text-sm font-medium text-white">
                        {brandSettings.outroAsset.originalFilename}
                      </p>
                      <p className="text-sm text-slate-400">
                        {formatDuration(brandSettings.outroAsset.durationSeconds)} ·{" "}
                        {formatDimensions(brandSettings.outroAsset.width, brandSettings.outroAsset.height)}
                      </p>
                    </div>
                  ) : (
                    <div className="rounded-[20px] border border-white/10 bg-white/5 px-4 py-6 text-sm text-slate-400">
                      No outro is configured yet.
                    </div>
                  )}
                </div>
              </article>

              <article className="rounded-[28px] border border-white/10 bg-[rgba(7,12,21,0.45)] p-5">
                <div className="space-y-4">
                  <div className="space-y-1">
                    <p className="text-xs uppercase tracking-[0.28em] text-slate-400">
                      Select uploaded video
                    </p>
                    <select
                      value={selectedOutroId}
                      onChange={(event) => setSelectedOutroId(event.target.value)}
                      className="w-full rounded-[18px] border border-white/10 bg-slate-950/50 px-4 py-3 text-sm text-white outline-none"
                    >
                      <option value="">No outro</option>
                      {assets.map((asset) => (
                        <option key={asset.id} value={asset.id}>
                          {asset.originalFilename}
                        </option>
                      ))}
                    </select>
                  </div>

                  {selectedAsset ? (
                    <div className="space-y-2 rounded-[20px] border border-white/10 bg-white/5 p-3">
                      <video
                        controls
                        preload="metadata"
                        src={apiUrl(selectedAsset.previewUrl)}
                        className="aspect-video w-full rounded-[16px] bg-black object-cover"
                      />
                      <p className="text-sm text-white">{selectedAsset.originalFilename}</p>
                      <p className="text-sm text-slate-400">
                        {formatDuration(selectedAsset.durationSeconds)} ·{" "}
                        {formatDimensions(selectedAsset.width, selectedAsset.height)}
                      </p>
                    </div>
                  ) : null}

                  <div className="flex flex-wrap gap-3">
                    <button
                      type="button"
                      onClick={() => void handleSave()}
                      disabled={saving || loading}
                      className="rounded-full bg-white px-5 py-3 text-sm font-medium text-slate-950 transition hover:bg-emerald-200 disabled:cursor-not-allowed disabled:opacity-60"
                    >
                      {saving ? "Saving..." : "Save outro"}
                    </button>
                    <button
                      type="button"
                      onClick={() => void handleClear()}
                      disabled={saving || loading || !brandSettings?.outroAsset}
                      className="rounded-full border border-white/10 px-5 py-3 text-sm font-medium text-white transition hover:bg-white/6 disabled:cursor-not-allowed disabled:opacity-60"
                    >
                      Clear outro
                    </button>
                  </div>
                </div>
              </article>
            </div>
          )}
        </div>
      </section>
    </div>
  );
}
