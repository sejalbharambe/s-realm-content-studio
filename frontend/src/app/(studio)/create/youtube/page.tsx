"use client";

import { useRouter } from "next/navigation";
import { useMemo, useState } from "react";

import { WorkflowStepper } from "@/components/workflow-stepper";
import { apiUrl, readErrorMessage, type VideoProject } from "@/lib/content-studio-api";

const STEP_LABELS = ["Story", "Voice", "Backgrounds", "Subtitles", "Review", "Render"];
const MIN_STORY_LENGTH = 100;

function validate(projectName: string, storyText: string) {
  return {
    projectName: projectName.trim() ? "" : "Project name is required",
    storyText: !storyText.trim()
      ? "Story is required"
      : storyText.trim().length < MIN_STORY_LENGTH
        ? `Story must be at least ${MIN_STORY_LENGTH} characters`
        : "",
  };
}

export default function YoutubeProjectCreatePage() {
  const router = useRouter();
  const [projectName, setProjectName] = useState("");
  const [storyText, setStoryText] = useState("");
  const [submitted, setSubmitted] = useState(false);
  const [isSaving, setIsSaving] = useState(false);
  const [formError, setFormError] = useState<string | null>(null);

  const errors = useMemo(() => validate(projectName, storyText), [projectName, storyText]);
  const canContinue = !errors.projectName && !errors.storyText && !isSaving;
  const showProjectError = submitted && errors.projectName;
  const showStoryError = submitted && errors.storyText;

  const handleContinue = async () => {
    setSubmitted(true);
    setFormError(null);

    if (!canContinue) {
      return;
    }

    setIsSaving(true);

    try {
      const response = await fetch(apiUrl("/api/projects"), {
        method: "POST",
        headers: {
          "Content-Type": "application/json",
        },
        body: JSON.stringify({
          projectName: projectName.trim(),
          storyText: storyText.trim(),
        }),
      });

      if (!response.ok) {
        throw new Error(await readErrorMessage(response));
      }

      const project = (await response.json()) as VideoProject;
      router.push(`/create/youtube/${project.id}/voice`);
    } catch (error) {
      const message = error instanceof Error ? error.message : "Unable to create project";
      setFormError(message);
    } finally {
      setIsSaving(false);
    }
  };

  return (
    <div className="mx-auto flex max-w-4xl flex-col gap-6">
      <section className="space-y-4">
        <div className="space-y-2">
          <p className="brand-kicker text-xs">
            Generate YouTube Video
          </p>
          <WorkflowStepper activeStep={1} labels={STEP_LABELS} />
        </div>
      </section>

      <section className="brand-surface rounded-[32px] px-6 py-6 md:px-8 md:py-8">
        <div className="space-y-5">
          {formError ? (
            <div className="rounded-[22px] border border-[rgba(255,138,120,0.18)] bg-[rgba(255,138,120,0.1)] px-4 py-3 text-sm text-[#9d3f4b]">
              {formError}
            </div>
          ) : null}

          <div className="space-y-2">
            <label htmlFor="projectName" className="text-xs uppercase tracking-[0.28em] text-[color:var(--muted)]">
              Project name
            </label>
            <input
              id="projectName"
              value={projectName}
              onChange={(event) => setProjectName(event.target.value)}
              className="brand-input w-full rounded-[20px] px-4 py-3 text-sm transition"
              placeholder="Project name"
            />
            {showProjectError ? (
              <p className="text-xs text-[#9d3f4b]">{errors.projectName}</p>
            ) : null}
          </div>

          <div className="space-y-2">
            <label htmlFor="storyText" className="text-xs uppercase tracking-[0.28em] text-[color:var(--muted)]">
              Story
            </label>
            <textarea
              id="storyText"
              value={storyText}
              onChange={(event) => setStoryText(event.target.value)}
              rows={12}
              className="brand-input min-h-[320px] w-full resize-y rounded-[20px] px-4 py-3 text-sm leading-6 transition"
              placeholder="Story"
            />
            {showStoryError ? <p className="text-xs text-[#9d3f4b]">{errors.storyText}</p> : null}
          </div>

          <div className="flex flex-wrap items-center justify-between gap-3 pt-2">
            <button
              type="button"
              onClick={() => router.push("/dashboard")}
              className="brand-secondary px-5 py-3 text-sm font-medium"
            >
              Cancel
            </button>

            <button
              type="button"
              onClick={() => void handleContinue()}
              disabled={!canContinue}
              className="brand-cta px-5 py-3 text-sm font-medium text-white disabled:opacity-50"
            >
              Continue
            </button>
          </div>

        </div>
      </section>
    </div>
  );
}
