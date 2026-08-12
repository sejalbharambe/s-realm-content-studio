"use client";

import Link from "next/link";
import { usePathname } from "next/navigation";
import type { ReactNode } from "react";

const navigation = [
  { href: "/dashboard", label: "Dashboard" },
  { href: "/create", label: "Create" },
  { href: "/weekly-batches", label: "Weekly Batches" },
  { href: "/uploaded-videos", label: "Uploaded Videos" },
  { href: "/generated-videos", label: "Generated Videos" },
  { href: "/stories", label: "Stories" },
  { href: "/voices", label: "Voices" },
  { href: "/published", label: "Published" },
  { href: "/settings", label: "Settings" },
];

type StudioShellProps = {
  children: ReactNode;
};

export function StudioShell({ children }: StudioShellProps) {
  const pathname = usePathname();

  return (
    <div className="brand-theme min-h-screen bg-transparent text-[color:var(--foreground)]">
      <div className="mx-auto flex min-h-screen w-full max-w-[1600px] flex-col gap-6 px-4 py-4 md:px-6 lg:flex-row lg:px-8 lg:py-6">
        <aside className="brand-panel flex flex-col gap-6 rounded-[32px] px-4 py-5 lg:w-72 lg:shrink-0 lg:justify-between">
          <div className="space-y-8">
            <Link href="/dashboard" className="block">
              <div className="flex items-center gap-3">
                <div className="flex h-11 w-11 items-center justify-center rounded-2xl brand-gradient text-sm font-semibold text-white shadow-[0_14px_30px_rgba(255,138,120,0.2)]">
                  SR
                </div>
                <div className="space-y-0.5">
                  <p className="brand-kicker text-[10px]">S-Realm Content Studio</p>
                  <p className="text-base font-semibold tracking-tight text-[color:var(--foreground)]">
                    Creative Studio
                  </p>
                </div>
              </div>
            </Link>

            <nav className="flex flex-wrap gap-2 lg:flex-col">
              {navigation.map((item) => {
                const active =
                  pathname === item.href || (item.href !== "/dashboard" && pathname.startsWith(item.href));

                return (
                  <Link
                    key={item.href}
                    href={item.href}
                    className={[
                      "rounded-full px-4 py-2 text-sm transition",
                      active
                        ? "brand-chip brand-chip-active font-medium text-[color:var(--foreground)] shadow-[0_14px_28px_rgba(255,138,120,0.16)]"
                        : "text-[color:var(--muted)] hover:border-[rgba(99,216,210,0.24)] hover:bg-[rgba(255,255,255,0.96)] hover:text-[color:var(--foreground)]",
                    ].join(" ")}
                  >
                    {item.label}
                  </Link>
                );
              })}
            </nav>
          </div>
        </aside>

        <main className="min-w-0 flex-1">{children}</main>
      </div>
    </div>
  );
}
