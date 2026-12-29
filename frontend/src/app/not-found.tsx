import Link from "next/link";
import { Button } from "@/components/ui/button";

export default function NotFound() {
  return (
    <div className="mx-auto flex max-w-lg flex-col items-center justify-center px-6 py-32 text-center">
      <p className="font-mono text-xs tracking-[0.16em] uppercase text-[var(--ink-muted)]">
        Side B · Track 404
      </p>
      <h1 className="font-display mt-3 text-4xl font-bold tracking-tight">
        That record isn&apos;t in the crate.
      </h1>
      <p className="mt-3 text-sm text-[var(--ink-secondary)]">
        This page may have been moved, hidden, or not pressed yet.
      </p>
      <Button asChild className="mt-7">
        <Link href="/">Back to Explore</Link>
      </Button>
    </div>
  );
}
