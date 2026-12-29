import Link from "next/link";

export function SiteFooter() {
  return (
    <footer className="mt-20 border-t border-[var(--border)]">
      <div className="mx-auto flex max-w-[1280px] flex-col items-start justify-between gap-4 px-5 py-8 text-xs text-[var(--ink-muted)] sm:flex-row sm:items-center sm:px-8">
        <div className="flex items-center gap-3">
          <span className="font-display text-sm font-semibold text-[var(--ink)]">
            JamBridge
          </span>
          <span aria-hidden="true">·</span>
          <span>Turn musical ideas into organized collaborations.</span>
        </div>
        <div className="flex flex-wrap items-center gap-5 font-mono text-[11px] uppercase tracking-[0.06em]">
          <Link href="/" className="hover:text-[var(--ink)] transition-colors">
            Explore
          </Link>
          <Link
            href="/opportunities"
            className="hover:text-[var(--ink)] transition-colors"
          >
            Open Calls
          </Link>
          <Link
            href="/projects"
            className="hover:text-[var(--ink)] transition-colors"
          >
            Sessions
          </Link>
          <Link
            href="/ai-match"
            className="hover:text-[var(--ink)] transition-colors"
          >
            AI Match
          </Link>
        </div>
      </div>
    </footer>
  );
}
