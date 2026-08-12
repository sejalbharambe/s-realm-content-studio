import type { ReactNode } from "react";

type EmptyStateProps = {
  title: string;
  description?: string;
  action?: ReactNode;
};

export function EmptyState({ title, description, action }: EmptyStateProps) {
  return (
    <section className="brand-surface rounded-[30px] px-6 py-10 text-center">
      <div className="mx-auto flex max-w-md flex-col items-center gap-4">
        <div className="flex h-12 w-12 items-center justify-center rounded-full brand-gradient text-sm font-semibold text-white shadow-[0_12px_24px_rgba(255,138,120,0.16)]">
          SR
        </div>
        <div className="space-y-2">
          <h2 className="text-lg font-semibold text-[color:var(--foreground)]">{title}</h2>
          {description ? <p className="text-sm leading-6 text-[color:var(--muted)]">{description}</p> : null}
        </div>
        {action ? <div className="pt-2">{action}</div> : null}
      </div>
    </section>
  );
}
