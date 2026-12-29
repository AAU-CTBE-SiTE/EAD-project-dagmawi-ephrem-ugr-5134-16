"use client";

import { AlertTriangle, RotateCcw } from "lucide-react";
import { Button } from "@/components/ui/button";

export default function GlobalError({
  error,
  reset,
}: {
  error: Error & { digest?: string };
  reset: () => void;
}) {
  return (
    <div className="mx-auto flex max-w-lg flex-col items-center justify-center px-6 py-28 text-center">
      <span className="mb-5 flex h-12 w-12 items-center justify-center rounded-full border border-[var(--status-closed-border)] bg-[var(--status-closed-bg)] text-[var(--status-closed-fg)]">
        <AlertTriangle className="h-5 w-5" aria-hidden="true" />
      </span>
      <h1 className="font-display text-2xl font-bold tracking-tight">
        Something cut out mid-take
      </h1>
      <p className="mt-2 text-sm text-[var(--ink-secondary)]">
        {error.message || "We hit an unexpected problem loading this page."}
      </p>
      <Button className="mt-6" onClick={reset}>
        <RotateCcw className="h-4 w-4" aria-hidden="true" />
        Reload take
      </Button>
    </div>
  );
}
