import type { ReactNode } from "react";

import { StudioShell } from "@/components/studio-shell";

export default function StudioLayout({ children }: Readonly<{ children: ReactNode }>) {
  return <StudioShell>{children}</StudioShell>;
}

