import { ArrowUpRight, CalendarClock, MapPin } from "lucide-react";
import Link from "next/link";
import { VinylSleeve, WaveformStrip } from "@/components/music/vinyl-art";
import { Badge } from "@/components/ui/badge";
import {
  buildWaveformFromSeed,
  formatEnumLabel,
  formatLocation,
  getInitials,
  pickSleevePalette,
} from "@/lib/palette";
import type { MusicianProfile, Opportunity } from "@/lib/types";
import { cn } from "@/lib/utils";

const WAVE_ACCENTS = [
  "bg-[#6ee7b7]",
  "bg-[#8ab4f8]",
  "bg-[#f6b970]",
  "bg-[#d8b4fe]",
  "bg-[#fda4af]",
  "bg-[#d4d4d8]",
];

function accentFor(seed: string): string {
  let h = 0;
  for (let i = 0; i < seed.length; i++) {
    h = (h * 31 + seed.charCodeAt(i)) >>> 0;
  }
  return WAVE_ACCENTS[h % WAVE_ACCENTS.length];
}

export function MusicianCrateCard({
  musician,
  variant = "tall",
}: {
  musician: MusicianProfile;
  variant?: "tall" | "compact" | "poster";
}) {
  const palette = pickSleevePalette(musician.userId);
  const location = formatLocation(musician.city, musician.country);
  const waveform = buildWaveformFromSeed(musician.userId, 24);
  const waveAccent = accentFor(musician.userId);

  if (variant === "compact") {
    return (
      <Link
        href={`/musicians/${musician.userId}`}
        className="group block break-inside-avoid rounded-[22px] border border-[var(--border)] bg-[var(--surface)] p-4 transition-all duration-200 hover:-translate-y-0.5 hover:border-[var(--border-strong)]"
      >
        <div className="flex items-start gap-4">
          <VinylSleeve
            palette={palette}
            initials={getInitials(musician.displayName)}
            showDisc={false}
            className="aspect-square w-20 shrink-0"
          />
          <div className="min-w-0 flex-1">
            <div className="flex items-start justify-between gap-2">
              <h3 className="font-display truncate text-lg font-bold tracking-tight">
                {musician.displayName}
              </h3>
              <ArrowUpRight
                aria-hidden="true"
                className="h-4 w-4 shrink-0 text-[var(--ink-muted)] transition-transform duration-200 group-hover:translate-x-0.5 group-hover:-translate-y-0.5 group-hover:text-[var(--ink)]"
              />
            </div>
            {location && (
              <p className="mt-0.5 flex items-center gap-1 text-[11px] text-[var(--ink-muted)]">
                <MapPin className="h-3 w-3 shrink-0" aria-hidden="true" />
                <span className="truncate">{location}</span>
              </p>
            )}
            <div className="mt-2.5 flex flex-wrap gap-1">
              <Badge variant="mono">{formatEnumLabel(musician.experienceLevel)}</Badge>
              <Badge variant="mono">{formatEnumLabel(musician.collaborationMode)}</Badge>
            </div>
          </div>
        </div>

        {musician.bio && (
          <p className="mt-3 line-clamp-2 text-xs leading-relaxed text-[var(--ink-secondary)]">
            {musician.bio}
          </p>
        )}

        <div className="mt-3.5 flex flex-wrap gap-1.5 border-t border-[var(--border)] pt-3">
          {musician.musicalRoles.slice(0, 3).map((r) => (
            <Badge key={r} variant="mono">
              {r}
            </Badge>
          ))}
          {musician.genres.slice(0, 2).map((g) => (
            <Badge key={g}>{g}</Badge>
          ))}
        </div>
      </Link>
    );
  }

  return (
    <Link
      href={`/musicians/${musician.userId}`}
      className={cn(
        "group block break-inside-avoid rounded-[24px] border border-[var(--border)] bg-[var(--surface)] transition-all duration-200 hover:-translate-y-0.5 hover:border-[var(--border-strong)]",
        variant === "poster" ? "p-4" : "p-5"
      )}
    >
      <VinylSleeve
        palette={palette}
        initials={getInitials(musician.displayName)}
        label={musician.displayName}
        sublabel={`${musician.musicalRoles[0] ?? "MUSICIAN"} · ${formatEnumLabel(musician.collaborationMode)}`}
        showDisc={variant === "tall"}
        className={cn(
          "w-full",
          variant === "tall" ? "aspect-[4/3.6]" : "aspect-[5/4]"
        )}
      />

      <div className="mt-4 flex items-center justify-between gap-2">
        <div className="min-w-0">
          <h3 className="font-display truncate text-xl font-bold tracking-tight">
            {musician.displayName}
          </h3>
          {location && (
            <p className="mt-0.5 flex items-center gap-1 text-xs text-[var(--ink-muted)]">
              <MapPin className="h-3 w-3 shrink-0" aria-hidden="true" />
              <span className="truncate">{location}</span>
            </p>
          )}
        </div>
        <Badge variant="mono" className="shrink-0">
          {formatEnumLabel(musician.experienceLevel)}
        </Badge>
      </div>

      {musician.bio && (
        <p
          className={cn(
            "mt-3 text-xs leading-relaxed text-[var(--ink-secondary)]",
            variant === "tall" ? "line-clamp-3" : "line-clamp-2"
          )}
        >
          {musician.bio}
        </p>
      )}

      {variant === "tall" && (
        <WaveformStrip
          bars={waveform}
          progress={0.48}
          className="mt-4 h-8"
          accentClassName={waveAccent}
        />
      )}

      <div className="mt-4 flex flex-wrap gap-1.5 border-t border-[var(--border)] pt-3.5">
        {musician.musicalRoles.slice(0, 3).map((r) => (
          <Badge key={r} variant="mono">
            {r}
          </Badge>
        ))}
        {musician.genres.slice(0, 2).map((g) => (
          <Badge key={g}>{g}</Badge>
        ))}
        {musician.skills.slice(0, 2).map((s) => (
          <Badge key={s}>{s}</Badge>
        ))}
      </div>
    </Link>
  );
}

function formatDeadline(iso?: string | null): string | null {
  if (!iso) return null;
  const date = new Date(iso);
  if (Number.isNaN(date.getTime())) return null;
  return date.toLocaleDateString(undefined, { month: "short", day: "numeric" });
}

export function OpportunityCrateCard({
  opportunity,
  featured = false,
}: {
  opportunity: Opportunity;
  featured?: boolean;
}) {
  const palette = pickSleevePalette(opportunity.id);
  const location = formatLocation(opportunity.city, opportunity.country);
  const waveform = buildWaveformFromSeed(opportunity.id, featured ? 34 : 22);
  const waveAccent = accentFor(opportunity.id);
  const deadline = formatDeadline(opportunity.deadline);

  const statusVariant =
    opportunity.status === "OPEN" && !opportunity.expired
      ? "open"
      : opportunity.status === "FILLED" || opportunity.status === "PAUSED"
        ? "pending"
        : "closed";

  return (
    <Link
      href={`/opportunities/${opportunity.id}`}
      className={cn(
        "group block break-inside-avoid rounded-[24px] border border-[var(--border)] bg-[var(--surface)] transition-all duration-200 hover:-translate-y-0.5 hover:border-[var(--border-strong)]",
        featured ? "p-6 sm:p-7" : "p-5"
      )}
    >
      <div
        className={cn(
          "flex gap-5",
          featured ? "flex-col sm:flex-row sm:items-center" : "flex-col"
        )}
      >
        <VinylSleeve
          palette={palette}
          initials={getInitials(opportunity.title)}
          sublabel={opportunity.genre ?? "Open Call"}
          showDisc={featured}
          className={cn(
            "shrink-0",
            featured ? "aspect-square w-32 sm:w-40" : "aspect-[16/9] w-full"
          )}
        />

        <div className="min-w-0 flex-1">
          <div className="flex flex-wrap items-center gap-2">
            <Badge variant={statusVariant}>
              {opportunity.expired ? "EXPIRED" : opportunity.status}
            </Badge>
            <Badge variant="mono">
              {formatEnumLabel(opportunity.experienceLevel)}
            </Badge>
            <Badge variant="mono">
              {formatEnumLabel(opportunity.collaborationMode)}
            </Badge>
            {deadline && (
              <span className="inline-flex items-center gap-1 font-mono text-[10px] text-[var(--ink-muted)]">
                <CalendarClock className="h-3 w-3" aria-hidden="true" />
                Due {deadline}
              </span>
            )}
          </div>

          <h3
            className={cn(
              "font-display mt-3 font-bold tracking-tight text-[var(--ink)]",
              featured ? "text-2xl sm:text-3xl" : "text-xl"
            )}
          >
            {opportunity.title}
          </h3>

          {location && (
            <p className="mt-1 flex items-center gap-1 text-xs text-[var(--ink-muted)]">
              <MapPin className="h-3 w-3 shrink-0" aria-hidden="true" />
              {location}
            </p>
          )}

          <p
            className={cn(
              "mt-2.5 text-sm leading-relaxed text-[var(--ink-secondary)]",
              featured ? "line-clamp-3" : "line-clamp-2"
            )}
          >
            {opportunity.description}
          </p>
        </div>
      </div>

      <WaveformStrip
        bars={waveform}
        progress={0.38}
        className={cn("mt-5", featured ? "h-10" : "h-7")}
        accentClassName={waveAccent}
      />

      <div className="mt-4 flex flex-wrap items-center justify-between gap-2 border-t border-[var(--border)] pt-3.5">
        <div className="flex flex-wrap gap-1.5">
          {opportunity.roleRequirements.map((req) => (
            <Badge
              key={req.id}
              variant={req.remainingPositions > 0 ? "pending" : "mono"}
            >
              {req.musicalRole} ·{" "}
              {req.remainingPositions > 0
                ? `${req.remainingPositions} left`
                : "Filled"}
            </Badge>
          ))}
        </div>

        <span className="inline-flex items-center gap-1 font-mono text-[11px] uppercase tracking-[0.06em] text-[var(--ink-muted)] transition-colors group-hover:text-[var(--ink)]">
          {opportunity.remainingPositions} open
          <ArrowUpRight className="h-3.5 w-3.5" aria-hidden="true" />
        </span>
      </div>
    </Link>
  );
}
