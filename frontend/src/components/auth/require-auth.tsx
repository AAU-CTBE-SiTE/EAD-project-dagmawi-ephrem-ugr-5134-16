"use client";

import { Disc3 } from "lucide-react";
import { usePathname, useRouter } from "next/navigation";
import * as React from "react";
import { useAuth } from "./auth-context";

/**
 * Client-side route guard for authenticated JamBridge pages.
 * Shows a tactile spinning-vinyl state while hydrating, and redirects unauthenticated
 * visitors to `/auth?next=<currentPath>`.
 */
export function RequireAuth({ children }: { children: React.ReactNode }) {
  const { isAuthenticated, isLoading } = useAuth();
  const router = useRouter();
  const pathname = usePathname();

  React.useEffect(() => {
    if (!isLoading && !isAuthenticated) {
      const next = pathname && pathname !== "/" ? `?next=${encodeURIComponent(pathname)}` : "";
      router.replace(`/auth${next}`);
    }
  }, [isLoading, isAuthenticated, pathname, router]);

  if (isLoading || !isAuthenticated) {
    return (
      <div
        role="status"
        aria-live="polite"
        className="mx-auto flex min-h-[60dvh] max-w-[1280px] flex-col items-center justify-center gap-4 px-6 py-24 text-center"
      >
        <Disc3
          aria-hidden="true"
          className="h-9 w-9 animate-spin text-[var(--ink-muted)] [animation-duration:2.6s]"
        />
        <p className="font-mono text-xs tracking-[0.12em] uppercase text-[var(--ink-muted)]">
          {isLoading ? "Checking your backstage pass..." : "Redirecting to sign in..."}
        </p>
      </div>
    );
  }

  return <>{children}</>;
}

/** Prevents open-redirect bugs by accepting only same-origin relative paths. */
export function sanitizeNextPath(raw: string | null | undefined): string {
  if (!raw) return "/";
  const trimmed = raw.trim();
  if (!trimmed.startsWith("/") || trimmed.startsWith("//") || trimmed.includes("\\")) {
    return "/";
  }
  return trimmed;
}
