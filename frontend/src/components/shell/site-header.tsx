"use client";

import { Bell, LogOut, Menu, Moon, Plus, Search, Sparkles, Sun, User, X } from "lucide-react";
import Link from "next/link";
import { usePathname, useRouter } from "next/navigation";
import * as React from "react";
import { useAuth } from "@/components/auth/auth-context";
import { useTheme } from "@/components/providers";
import { Button } from "@/components/ui/button";
import { cn } from "@/lib/utils";

const NAV_ITEMS = [
  { href: "/", label: "Explore" },
  { href: "/opportunities", label: "Open Calls" },
  { href: "/projects", label: "Sessions" },
  { href: "/ai-match", label: "AI Match", icon: Sparkles },
] as const;

export function SiteHeader() {
  const pathname = usePathname();
  const router = useRouter();
  const { theme, toggleTheme } = useTheme();
  const { user, isAuthenticated, logout } = useAuth();
  const [mobileOpen, setMobileOpen] = React.useState(false);
  const [menuOpen, setMenuOpen] = React.useState(false);
  const [mounted, setMounted] = React.useState(false);
  const menuRef = React.useRef<HTMLDivElement>(null);

  React.useEffect(() => {
    setMounted(true);
  }, []);

  React.useEffect(() => {
    setMobileOpen(false);
    setMenuOpen(false);
  }, [pathname]);

  React.useEffect(() => {
    if (!menuOpen) return;
    const onPointerDown = (event: MouseEvent) => {
      if (menuRef.current && !menuRef.current.contains(event.target as Node)) {
        setMenuOpen(false);
      }
    };
    const onKeyDown = (event: KeyboardEvent) => {
      if (event.key === "Escape") setMenuOpen(false);
    };
    document.addEventListener("mousedown", onPointerDown);
    document.addEventListener("keydown", onKeyDown);
    return () => {
      document.removeEventListener("mousedown", onPointerDown);
      document.removeEventListener("keydown", onKeyDown);
    };
  }, [menuOpen]);

  const userInitial = user?.email?.charAt(0).toUpperCase() || "J";

  const handleLogout = () => {
    logout();
    setMenuOpen(false);
    router.push("/");
  };

  const isActive = (href: string) => {
    if (href === "/") return pathname === "/" || pathname.startsWith("/discover");
    return pathname.startsWith(href);
  };

  return (
    <header className="sticky top-0 z-50 border-b border-[var(--border)] bg-[var(--header-bg)] backdrop-blur-xl">
      <div className="mx-auto flex h-16 max-w-[1280px] items-center justify-between gap-4 px-5 sm:px-8">
        {/* Left: Brand mark */}
        <Link
          href="/"
          className="group flex shrink-0 items-center gap-2.5 text-[var(--ink)] focus-visible:outline-none"
        >
          <span
            aria-hidden="true"
            className="relative flex h-8 w-8 items-center justify-center rounded-full border border-[var(--border-strong)] bg-[var(--surface-soft)] transition-transform duration-300 group-hover:rotate-45"
          >
            <svg viewBox="0 0 24 24" className="h-4 w-4" fill="none">
              <circle
                cx="12"
                cy="12"
                r="8"
                stroke="currentColor"
                strokeWidth="1.5"
                strokeOpacity="0.45"
              />
              <path
                d="M7 12h1.8l1.6-4 2.2 8 1.9-5.5L15.6 12H17"
                stroke="currentColor"
                strokeWidth="1.7"
                strokeLinecap="round"
                strokeLinejoin="round"
              />
            </svg>
          </span>
          <span className="font-display text-[17px] font-bold tracking-[-0.03em]">
            JamBridge
          </span>
        </Link>

        {/* Center: Floating Pill Navigation (desktop) */}
        <nav
          aria-label="Primary"
          className="hidden items-center rounded-full border border-[var(--border)] bg-[var(--surface)]/80 p-1 md:flex"
        >
          <ul className="flex items-center gap-0.5">
            {NAV_ITEMS.map(({ href, label, ...rest }) => {
              const Icon = "icon" in rest ? rest.icon : null;
              const active = isActive(href);
              return (
                <li key={href}>
                  <Link
                    href={href}
                    aria-current={active ? "page" : undefined}
                    className={cn(
                      "inline-flex items-center gap-1.5 rounded-full px-4 py-1.5 text-[13px] font-medium whitespace-nowrap transition-all duration-150",
                      active
                        ? "bg-[var(--ink)] text-[var(--bg)] shadow-sm"
                        : "text-[var(--ink-secondary)] hover:bg-[var(--surface-soft)] hover:text-[var(--ink)]"
                    )}
                  >
                    {Icon && <Icon className="h-3.5 w-3.5" aria-hidden="true" />}
                    <span>{label}</span>
                  </Link>
                </li>
              );
            })}
          </ul>
        </nav>

        {/* Right: Actions */}
        <div className="flex shrink-0 items-center gap-1.5 sm:gap-2">
          <Link
            href="/discover"
            aria-label="Quick search"
            className="hidden h-9 items-center gap-2 rounded-full border border-[var(--border)] bg-[var(--surface)] px-3 text-xs text-[var(--ink-muted)] transition-colors hover:border-[var(--border-strong)] hover:text-[var(--ink)] lg:inline-flex"
          >
            <Search className="h-3.5 w-3.5" aria-hidden="true" />
            <span>Search</span>
            <kbd className="rounded border border-[var(--border)] bg-[var(--surface-soft)] px-1.5 py-0.5 font-mono text-[10px]">
              ⌘K
            </kbd>
          </Link>

          <button
            type="button"
            onClick={toggleTheme}
            aria-label={
              mounted
                ? theme === "dark"
                  ? "Switch to light mode"
                  : "Switch to dark mode"
                : "Toggle color theme"
            }
            className="inline-flex h-9 w-9 cursor-pointer items-center justify-center rounded-full border border-[var(--border)] bg-[var(--surface)] text-[var(--ink-secondary)] transition-colors hover:border-[var(--border-strong)] hover:text-[var(--ink)]"
          >
            {mounted && theme === "light" ? (
              <Moon className="h-4 w-4" aria-hidden="true" />
            ) : (
              <Sun className="h-4 w-4" aria-hidden="true" />
            )}
          </button>

          <Link
            href="/notifications"
            aria-label="Notifications"
            className="relative inline-flex h-9 w-9 items-center justify-center rounded-full border border-[var(--border)] bg-[var(--surface)] text-[var(--ink-secondary)] transition-colors hover:border-[var(--border-strong)] hover:text-[var(--ink)]"
          >
            <Bell className="h-4 w-4" aria-hidden="true" />
          </Link>

          {mounted && isAuthenticated ? (
            <div ref={menuRef} className="relative hidden sm:block">
              <button
                type="button"
                onClick={() => setMenuOpen((prev) => !prev)}
                aria-expanded={menuOpen}
                aria-haspopup="true"
                aria-label="Account menu"
                className="inline-flex h-9 cursor-pointer items-center gap-2 rounded-full border border-[var(--border-strong)] bg-[var(--surface)] pl-1.5 pr-3 text-xs font-medium text-[var(--ink)] transition-colors hover:bg-[var(--surface-soft)]"
              >
                <span className="flex h-6 w-6 items-center justify-center rounded-full bg-[var(--ink)] font-mono text-[11px] font-bold text-[var(--bg)]">
                  {userInitial}
                </span>
                <span className="max-w-[120px] truncate">{user?.email}</span>
              </button>

              {menuOpen && (
                <div className="absolute right-0 mt-2 w-60 rounded-2xl border border-[var(--border-strong)] bg-[var(--bg-elevated)] p-2 shadow-[0_18px_40px_-16px_rgba(0,0,0,0.65)]">
                  <div className="border-b border-[var(--border)] px-3 py-2">
                    <p className="font-mono text-[10px] tracking-[0.08em] uppercase text-[var(--ink-muted)]">
                      Signed in as
                    </p>
                    <p className="mt-0.5 truncate text-xs font-medium text-[var(--ink)]">
                      {user?.email}
                    </p>
                  </div>
                  <div className="mt-1 flex flex-col gap-0.5">
                    <Link
                      href="/discover"
                      className="flex items-center gap-2 rounded-xl px-3 py-2 text-xs text-[var(--ink-secondary)] transition-colors hover:bg-[var(--surface-soft)] hover:text-[var(--ink)]"
                    >
                      <User className="h-3.5 w-3.5" aria-hidden="true" />
                      My profile (JAM-30)
                    </Link>
                    <button
                      type="button"
                      onClick={handleLogout}
                      className="flex w-full cursor-pointer items-center gap-2 rounded-xl px-3 py-2 text-left text-xs text-[var(--status-closed-fg)] transition-colors hover:bg-[var(--status-closed-bg)]"
                    >
                      <LogOut className="h-3.5 w-3.5" aria-hidden="true" />
                      Sign out
                    </button>
                  </div>
                </div>
              )}
            </div>
          ) : (
            <Button asChild size="sm" className="hidden sm:inline-flex">
              <Link href="/auth">
                <Plus className="h-3.5 w-3.5" aria-hidden="true" />
                <span>Sign in</span>
              </Link>
            </Button>
          )}

          <button
            type="button"
            aria-label={mobileOpen ? "Close menu" : "Open menu"}
            aria-expanded={mobileOpen}
            aria-controls="mobile-primary-nav"
            onClick={() => setMobileOpen((prev) => !prev)}
            className="inline-flex h-9 w-9 cursor-pointer items-center justify-center rounded-full border border-[var(--border)] bg-[var(--surface)] text-[var(--ink)] md:hidden"
          >
            {mobileOpen ? (
              <X className="h-4 w-4" aria-hidden="true" />
            ) : (
              <Menu className="h-4 w-4" aria-hidden="true" />
            )}
          </button>
        </div>
      </div>

      {/* Responsive mobile drawer */}
      {mobileOpen && (
        <nav
          id="mobile-primary-nav"
          aria-label="Mobile primary"
          className="border-t border-[var(--border)] bg-[var(--bg-elevated)] px-5 py-4 md:hidden"
        >
          <ul className="flex flex-col gap-1.5">
            {NAV_ITEMS.map(({ href, label, ...rest }) => {
              const Icon = "icon" in rest ? rest.icon : null;
              const active = isActive(href);
              return (
                <li key={href}>
                  <Link
                    href={href}
                    aria-current={active ? "page" : undefined}
                    className={cn(
                      "flex items-center gap-2 rounded-xl px-3.5 py-2.5 text-sm font-medium",
                      active
                        ? "bg-[var(--ink)] text-[var(--bg)]"
                        : "text-[var(--ink-secondary)] hover:bg-[var(--surface-soft)] hover:text-[var(--ink)]"
                    )}
                  >
                    {Icon && <Icon className="h-4 w-4" aria-hidden="true" />}
                    <span>{label}</span>
                  </Link>
                </li>
              );
            })}
            <li className="pt-2">
              {mounted && isAuthenticated ? (
                <button
                  type="button"
                  onClick={handleLogout}
                  className="flex w-full cursor-pointer items-center justify-center gap-2 rounded-full border border-[var(--status-closed-border)] bg-[var(--status-closed-bg)] px-4 py-2.5 text-sm font-medium text-[var(--status-closed-fg)]"
                >
                  <LogOut className="h-4 w-4" aria-hidden="true" />
                  Sign out ({user?.email})
                </button>
              ) : (
                <Button asChild className="w-full">
                  <Link href="/auth">Sign in / Join JamBridge</Link>
                </Button>
              )}
            </li>
          </ul>
        </nav>
      )}
    </header>
  );
}
