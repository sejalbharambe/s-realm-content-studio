type WorkflowStepperProps = {
  activeStep: number;
  labels: string[];
};

export function WorkflowStepper({ activeStep, labels }: WorkflowStepperProps) {
  return (
    <div className="flex flex-wrap items-center gap-2 text-xs uppercase tracking-[0.24em] text-[color:var(--muted)]">
      {labels.map((label, index) => {
        const stepNumber = index + 1;
        const isActive = stepNumber === activeStep;
        const isComplete = stepNumber < activeStep;

        return (
          <div key={label} className="flex items-center gap-2">
            <span
              className={[
                "rounded-full px-3 py-1 transition",
                isActive
                  ? "brand-chip brand-chip-active font-medium text-[color:var(--foreground)] shadow-[0_10px_26px_rgba(255,138,120,0.16)]"
                  : isComplete
                    ? "border border-[rgba(156,229,203,0.4)] bg-[rgba(156,229,203,0.18)] text-[#2d7f7a]"
                    : "brand-chip text-[color:var(--muted)]",
              ].join(" ")}
            >
              {stepNumber} {label}
            </span>
            {index < labels.length - 1 ? <span className="text-[color:var(--muted)]">→</span> : null}
          </div>
        );
      })}
    </div>
  );
}
