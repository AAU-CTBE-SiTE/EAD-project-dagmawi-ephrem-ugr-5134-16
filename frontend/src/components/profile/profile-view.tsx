"use client";

import {
  ArrowUpRight,
  Check,
  Copy,
  Eye,
  EyeOff,
  Loader2,
  MapPin,
  Pencil,
  Sparkles,
  X,
} from "lucide-react";
import Link from "next/link";
import * as React from "react";
import {
  TapeStamp,
  VinylSleeve,
  WaveformStrip,
} from "@/components/music/vinyl-art";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import {
  buildWaveformFromSeed,
  formatEnumLabel,
  formatLocation,
  getInitials,
  pickSleevePalette,
} from "@/lib/palette";
import type { UpsertProfilePayload } from "@/lib/profile-api";
import type { MusicianProfile } from "@/lib/types";
import { cn } from "@/lib/utils";
import { ProfileForm } from "./profile-form";

interface ProfileViewProps {
  profile: MusicianProfile;
  isOwner: boolean;
  onUpdateProfile?: (payload: UpsertProfilePayload) => Promise<void>;
  onToggleDiscoverability?: (next: boolean) => Promise<void>;
  isTogglingDiscoverability?: boolean;
}

export function ProfileView({
  profile,
  isOwner,
  onUpdateProfile,
  onToggleDiscoverability,
  isTogglingDiscoverability = false,
}: ProfileViewProps) {
  const [editOpen, setEditOpen] = React.useState(false);
  const [copied, setCopied] = React.useState(false);
  const palette = pickSleevePalette(profile.userId);
  const location = formatLocation(profile.city, profile.country);
  const waveform = buildWaveformFromSeed(profile.userId, 34);

  React.useEffect(() => {
    if (!editOpen) return;
    const onKeyDown = (event: KeyboardEvent) => {
      if (event.key === "Escape") setEditOpen(false);
    };
    document.addEventListener("keydown", onKeyDown);
    return () => document.removeEventListener("keydown", onKeyDown);
  }, [editOpen]);

  const handleCopyLink = async () => {
    try {
      const url = `${window.location.origin}/musicians/${profile.userId}`;
      await navigator.clipboard.writeText(url);
      setCopied(true);
      window.setTimeout(() => setCopied(false), 1800);
    } catch {
      // Clipboard unavailable in restricted browser context.
    }
  };

  const handleSave = async (payload: UpsertProfilePayload) => {
    if (!onUpdateProfile) return;
    await onUpdateProfile(payload);
    setEditOpen(false);
  };

  return (
    <div className="mx-auto max-w-[1280px] px-5 pt-8 pb-20 sm:px-8 lg:pt-12">
      {/* ─── Bandcamp × Vinyl Collector Hero Banner ─── */}
      <section className="relative overflow-hidden rounded-[28px] border border-[var(--border)] bg-[var(--surface)]">
        {/* Atmospheric editorial backdrop */}
        <div
          aria-hidden="true"
          className="relative h-44 w-full overflow-hidden border-b border-[var(--border)] sm:h-56"
        >
          <div className="absolute inset-0 bg-[radial-gradient(ellipse_75%_90%_at_18%_25%,var(--accent-soft),transparent_70%),radial-gradient(circle_at_88%_70%,rgba(255,255,255,0.06),transparent_48%)]" />
          <svg
            viewBox="0 0 800 220"
            preserveAspectRatio="none"
            className="absolute inset-0 h-full w-full opacity-[0.14]"
          >
            <circle cx="720" cy="110" r="190" fill="none" stroke="currentColor" strokeWidth="1" />
            <circle cx="720" cy="110" r="150" fill="none" stroke="currentColor" strokeWidth="0.9" />
            <circle cx="720" cy="110" r="110" fill="none" stroke="currentColor" strokeWidth="0.9" />
            <circle cx="720" cy="110" r="70" fill="none" stroke="currentColor" strokeWidth="0.9" />
          </svg>
          <div className="absolute right-6 bottom-5 hidden w-64 sm:block">
            <WaveformStrip bars={waveform} progress={0.44} className="h-9 opacity-60" />
          </div>
        </div>

        {/* Overlapping vinyl jacket + artist identity */}
        <div className="px-6 pb-8 sm:px-10 sm:pb-10">
          <div className="-mt-20 flex flex-col gap-6 sm:-mt-24 sm:flex-row sm:items-end sm:justify-between">
            <div className="flex flex-col gap-5 sm:flex-row sm:items-end">
              <div className="group w-36 shrink-0 -rotate-2 transition-transform duration-500 hover:rotate-0 sm:w-44">
                <VinylSleeve
                  palette={palette}
                  initials={getInitials(profile.displayName)}
                  sublabel={formatEnumLabel(profile.collaborationMode)}
                  className="aspect-square"
                />
              </div>

              <div className="pb-1">
                <div className="flex flex-wrap items-center gap-2">
                  <Badge variant={profile.discoverable ? "open" : "mono"}>
                    {profile.discoverable ? "Discoverable" : "Private"}
                  </Badge>
                  <Badge variant="mono">
                    {formatEnumLabel(profile.experienceLevel)}
                  </Badge>
                  <Badge variant="mono">
                    {formatEnumLabel(profile.collaborationMode)}
                  </Badge>
                </div>

                <h1 className="font-display mt-3 text-3xl font-bold tracking-[-0.03em] sm:text-5xl">
                  {profile.displayName}
                </h1>

                {location && (
                  <p className="mt-1.5 flex items-center gap-1.5 text-sm text-[var(--ink-secondary)]">
                    <MapPin className="h-3.5 w-3.5" aria-hidden="true" />
                    {location}
                  </p>
                )}
              </div>
            </div>

            {/* Action buttons */}
            <div className="flex flex-wrap items-center gap-2 pb-1">
              <Button variant="secondary" size="sm" onClick={handleCopyLink}>
                {copied ? (
                  <>
                    <Check className="h-3.5 w-3.5" aria-hidden="true" />
                    Copied link
                  </>
                ) : (
                  <>
                    <Copy className="h-3.5 w-3.5" aria-hidden="true" />
                    Share profile
                  </>
                )}
              </Button>
              {isOwner && onUpdateProfile && (
                <Button size="sm" onClick={() => setEditOpen(true)}>
                  <Pencil className="h-3.5 w-3.5" aria-hidden="true" />
                  Edit profile
                </Button>
              )}
            </div>
          </div>
        </div>
      </section>

      {/* ─── Spontaneous Asymmetrical Content Collage ─── */}
      <div className="mt-10 grid grid-cols-1 gap-7 lg:grid-cols-12 lg:items-start">
        {/* Left: Editorial Sound Notes (Bio) + Genres */}
        <div className="flex flex-col gap-7 lg:col-span-7">
          <article className="rounded-[24px] border border-dashed border-[var(--border-strong)] bg-[var(--bg-elevated)] p-6 sm:p-8">
            <TapeStamp className="mb-4">Liner Notes · About</TapeStamp>
            <p className="whitespace-pre-wrap text-[15px] leading-relaxed text-[var(--ink-secondary)]">
              {profile.bio?.trim() ||
                (isOwner
                  ? "Add a short note about what you play, your favorite records, and the sessions you want to join."
                  : "No liner notes added yet.")}
            </p>
          </article>

          {/* Musical Roles showcase */}
          <section className="rounded-[24px] border border-[var(--border)] bg-[var(--surface)] p-6 sm:p-7">
            <div className="mb-4 flex items-center justify-between">
              <h2 className="font-display text-lg font-bold tracking-tight">
                Musical Roles
              </h2>
              <span className="font-mono text-[11px] text-[var(--ink-muted)]">
                {profile.musicalRoles.length}
              </span>
            </div>
            <div className="flex flex-wrap gap-2">
              {profile.musicalRoles.map((role) => (
                <span
                  key={role}
                  className="inline-flex items-center gap-2 rounded-full border border-[var(--border-strong)] bg-[var(--surface-soft)] px-4 py-2 font-mono text-xs uppercase tracking-[0.06em] text-[var(--ink)]"
                >
                  <span
                    aria-hidden="true"
                    className="h-1.5 w-1.5 rounded-full bg-[var(--ring)]"
                  />
                  {role}
                </span>
              ))}
            </div>
          </section>

          {/* Genres & Skills offset split */}
          <div className="grid grid-cols-1 gap-7 sm:grid-cols-12">
            <section className="rounded-[24px] border border-[var(--border)] bg-[var(--surface)] p-6 sm:col-span-6">
              <h2 className="font-display mb-3.5 text-base font-bold tracking-tight">
                Genres &amp; Moods
              </h2>
              {profile.genres.length > 0 ? (
                <div className="flex flex-wrap gap-1.5">
                  {profile.genres.map((genre) => (
                    <Badge key={genre}>{genre}</Badge>
                  ))}
                </div>
              ) : (
                <p className="text-xs text-[var(--ink-muted)]">
                  No genres listed yet.
                </p>
              )}
            </section>

            <section className="rounded-[24px] border border-[var(--border)] bg-[var(--surface)] p-6 sm:col-span-6 sm:mt-4">
              <h2 className="font-display mb-3.5 text-base font-bold tracking-tight">
                Skills &amp; Gear
              </h2>
              {profile.skills.length > 0 ? (
                <div className="flex flex-wrap gap-1.5">
                  {profile.skills.map((skill) => (
                    <Badge key={skill} variant="mono">
                      {skill}
                    </Badge>
                  ))}
                </div>
              ) : (
                <p className="text-xs text-[var(--ink-muted)]">
                  No skills listed yet.
                </p>
              )}
            </section>
          </div>
        </div>

        {/* Right: Owner Privacy Control + Next-Step Musical Strip */}
        <aside className="flex flex-col gap-6 lg:col-span-5 lg:mt-4">
          {isOwner && onToggleDiscoverability && (
            <section className="rounded-[24px] border border-[var(--border-strong)] bg-[var(--surface)] p-6">
              <div className="flex items-start justify-between gap-4">
                <div>
                  <div className="flex items-center gap-2 text-sm font-semibold text-[var(--ink)]">
                    {profile.discoverable ? (
                      <Eye
                        className="h-4 w-4 text-[#6ee7b7]"
                        aria-hidden="true"
                      />
                    ) : (
                      <EyeOff
                        className="h-4 w-4 text-[var(--ink-muted)]"
                        aria-hidden="true"
                      />
                    )}
                    <span>
                      {profile.discoverable
                        ? "Visible in Explore"
                        : "Hidden from search"}
                    </span>
                  </div>
                  <p className="mt-1.5 text-xs leading-relaxed text-[var(--ink-secondary)]">
                    {profile.discoverable
                      ? "Other musicians and AI Match can find this public artist page. Your email is never exposed."
                      : "Only you can view this page right now. Everyone else receives a 404 unavailable response."}
                  </p>
                </div>

                <button
                  type="button"
                  role="switch"
                  disabled={isTogglingDiscoverability}
                  aria-checked={profile.discoverable}
                  aria-label="Toggle profile discoverability"
                  onClick={() => onToggleDiscoverability(!profile.discoverable)}
                  className={cn(
                    "relative inline-flex h-6 w-11 shrink-0 cursor-pointer items-center rounded-full border transition-colors disabled:opacity-50",
                    profile.discoverable
                      ? "border-[var(--status-open-border)] bg-[var(--status-open-fg)]/80"
                      : "border-[var(--border-strong)] bg-[var(--surface-soft)]"
                  )}
                >
                  {isTogglingDiscoverability ? (
                    <Loader2 className="mx-auto h-3 w-3 animate-spin text-[var(--ink)]" />
                  ) : (
                    <span
                      className={cn(
                        "inline-block h-4 w-4 rounded-full bg-[#141416] shadow transition-transform duration-150",
                        profile.discoverable ? "translate-x-6" : "translate-x-1"
                      )}
                    />
                  )}
                </button>
              </div>
            </section>
          )}

          {/* Editorial next-step CTA card */}
          <section className="rounded-[24px] border border-[var(--border)] bg-[var(--bg-elevated)] p-6 sm:rotate-[0.7deg]">
            <TapeStamp className="mb-3">Next Track</TapeStamp>
            <h2 className="font-display text-xl font-bold tracking-tight">
              {isOwner
                ? "Ready to jump into a session?"
                : `Collaborate with ${profile.displayName}`}
            </h2>
            <p className="mt-2 text-xs leading-relaxed text-[var(--ink-secondary)]">
              {isOwner
                ? "Browse open collaboration calls that match your roles or let the read-only AI Match scout surface projects for you."
                : "Discover open collaboration calls matching similar roles and genres across JamBridge."}
            </p>
            <div className="mt-5 flex flex-wrap gap-2">
              <Button asChild size="sm">
                <Link href="/opportunities">
                  Open Calls
                  <ArrowUpRight className="h-3.5 w-3.5" aria-hidden="true" />
                </Link>
              </Button>
              <Button asChild variant="secondary" size="sm">
                <Link href="/ai-match">
                  <Sparkles className="h-3.5 w-3.5" aria-hidden="true" />
                  AI Match
                </Link>
              </Button>
            </div>
          </section>
        </aside>
      </div>

      {/* ─── Owner Edit Slide-Over Drawer ─── */}
      {isOwner && editOpen && onUpdateProfile && (
        <div
          role="dialog"
          aria-modal="true"
          aria-labelledby="edit-profile-heading"
          className="fixed inset-0 z-50 flex justify-end"
        >
          <div
            className="fixed inset-0 bg-black/60 backdrop-blur-sm"
            onClick={() => setEditOpen(false)}
          />
          <div className="relative z-10 flex h-full w-full max-w-xl flex-col overflow-y-auto border-l border-[var(--border-strong)] bg-[var(--surface)] p-6 shadow-2xl sm:p-8">
            <div className="mb-6 flex items-start justify-between gap-4 border-b border-[var(--border)] pb-4">
              <div>
                <p className="font-mono text-[10px] tracking-[0.12em] uppercase text-[var(--ink-muted)]">
                  Studio Editor
                </p>
                <h2
                  id="edit-profile-heading"
                  className="font-display mt-1 text-2xl font-bold tracking-tight"
                >
                  Edit your artist page
                </h2>
              </div>
              <button
                type="button"
                aria-label="Close editor"
                onClick={() => setEditOpen(false)}
                className="inline-flex h-9 w-9 cursor-pointer items-center justify-center rounded-full border border-[var(--border)] bg-[var(--surface-soft)] text-[var(--ink-secondary)] hover:text-[var(--ink)]"
              >
                <X className="h-4 w-4" aria-hidden="true" />
              </button>
            </div>

            <ProfileForm
              initialProfile={profile}
              submitLabel="Save changes"
              onSubmitPayload={handleSave}
              onCancel={() => setEditOpen(false)}
            />
          </div>
        </div>
      )}
    </div>
  );
}
