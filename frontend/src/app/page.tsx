import { ArrowUpRight, Disc3, MapPin, Sparkles } from "lucide-react";
import Link from "next/link";
import {
  TapeStamp,
  VinylSleeve,
  WaveformStrip,
} from "@/components/music/vinyl-art";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import {
  CRATE_ARTISTS,
  FEATURED_ARTIST,
  FEATURED_CALL,
  MARQUEE_TAGS,
  VOCAL_CALL,
} from "@/data/showcase";

export default function HomePage() {
  const [leo, priya] = CRATE_ARTISTS;

  return (
    <div className="relative">
      {/* Subtle listening-room ambient wash (not neon, purely tonal) */}
      <div
        aria-hidden="true"
        className="pointer-events-none absolute inset-x-0 top-0 -z-10 h-[560px] bg-[radial-gradient(ellipse_62%_50%_at_72%_18%,var(--accent-soft),transparent_72%)]"
      />

      {/* ─── Editorial Hero ─── */}
      <section className="mx-auto grid max-w-[1280px] grid-cols-1 items-center gap-12 px-5 pt-12 pb-14 sm:px-8 lg:grid-cols-12 lg:gap-8 lg:pt-20 lg:pb-20">
        <div className="lg:col-span-6">
          <TapeStamp className="mb-6">
            <span className="h-1.5 w-1.5 rounded-full bg-emerald-400" />
            Late-night studio network
          </TapeStamp>

          <h1 className="font-display text-[clamp(2.8rem,6vw,4.9rem)] leading-[0.96] font-bold tracking-[-0.04em] text-[var(--ink)]">
            Make something
            <br />
            <span className="text-[var(--ink-secondary)]">worth pressing.</span>
          </h1>

          <p className="mt-6 max-w-md text-[15px] leading-relaxed text-[var(--ink-secondary)] sm:text-base">
            A calm, music-first home to discover independent players, post open
            session calls, and turn rough voice memos into finished tracks.
          </p>

          <div className="mt-8 flex flex-wrap items-center gap-3">
            <Button asChild size="lg">
              <Link href="/auth">
                Join the room
                <ArrowUpRight className="h-4 w-4" aria-hidden="true" />
              </Link>
            </Button>
            <Button asChild variant="secondary" size="lg">
              <Link href="/ai-match">
                <Sparkles className="h-4 w-4" aria-hidden="true" />
                Try AI Match
              </Link>
            </Button>
          </div>

          <p className="mt-7 font-mono text-[11px] tracking-[0.08em] uppercase text-[var(--ink-muted)]">
            Discover · Recruit · Collaborate · Complete
          </p>
        </div>

        {/* Spontaneous angled vinyl sleeve stack */}
        <div className="relative mx-auto w-full max-w-[500px] lg:col-span-6 lg:max-w-none">
          <div className="relative h-[360px] sm:h-[420px]">
            {/* Back left sleeve */}
            <div className="group absolute top-6 left-0 z-10 w-[56%] -rotate-6 transition-transform duration-500 hover:z-30 hover:-rotate-2 hover:-translate-y-2 sm:w-[48%]">
              <VinylSleeve
                palette="plum"
                initials="PK"
                label="Nocturne Sketches"
                sublabel="Priya Keys · 78 BPM"
                className="aspect-square"
              />
            </div>

            {/* Back right sleeve */}
            <div className="group absolute top-14 right-0 z-10 w-[54%] rotate-[7deg] transition-transform duration-500 hover:z-30 hover:rotate-2 hover:-translate-y-2 sm:w-[46%]">
              <VinylSleeve
                palette="amber"
                initials="LD"
                label="Neukölln Breaks"
                sublabel="Leo Drums · 118 BPM"
                className="aspect-square"
              />
            </div>

            {/* Hero front center sleeve */}
            <div className="group absolute bottom-2 left-1/2 z-20 w-[68%] -translate-x-1/2 -rotate-[1.5deg] transition-transform duration-500 hover:z-30 hover:rotate-0 hover:-translate-y-2 sm:w-[56%]">
              <VinylSleeve
                palette="midnight"
                initials="VG"
                label="Velvet Groove EP"
                sublabel="2 roles open · Remote"
                className="aspect-square"
              />
            </div>
          </div>
        </div>
      </section>

      {/* ─── Editorial Sound Marquee ─── */}
      <div
        aria-hidden="true"
        className="overflow-x-clip border-y border-[var(--border)] bg-[var(--bg-elevated)]/60 py-3.5"
      >
        <div className="jb-marquee-track items-center gap-8 font-mono text-[11px] tracking-[0.16em] uppercase text-[var(--ink-muted)]">
          {[...MARQUEE_TAGS, ...MARQUEE_TAGS].map((tag, idx) => (
            <span key={`${tag}-${idx}`} className="flex shrink-0 items-center gap-8">
              <span>{tag}</span>
              <span className="h-1 w-1 rounded-full bg-[var(--ink-muted)]/50" />
            </span>
          ))}
        </div>
      </div>

      {/* ─── Non-Uniform Spontaneous Editorial Feed ("Fresh in the Crate") ─── */}
      <section
        aria-labelledby="crate-heading"
        className="mx-auto max-w-[1280px] px-5 pt-16 pb-6 sm:px-8 lg:pt-24"
      >
        <div className="mb-10 flex flex-wrap items-end justify-between gap-4">
          <div>
            <p className="font-mono text-[11px] tracking-[0.14em] uppercase text-[var(--ink-muted)]">
              Curated Preview · Side A
            </p>
            <h2
              id="crate-heading"
              className="font-display mt-2 text-3xl font-bold tracking-[-0.03em] sm:text-4xl"
            >
              Fresh in the crate
            </h2>
          </div>
          <p className="max-w-xs text-xs leading-relaxed text-[var(--ink-muted)]">
            Illustrative session previews. Live profiles, open calls, and AI
            discovery plug in across JAM-29–34.
          </p>
        </div>

        {/* Asymmetrical 12-col editorial collage — intentionally NOT a uniform card grid */}
        <div className="grid grid-cols-1 gap-7 lg:grid-cols-12 lg:items-start">
          {/* 1. Tall Portrait Artist Spotlight */}
          <article className="group rounded-[24px] border border-[var(--border)] bg-[var(--surface)] p-5 transition-colors hover:border-[var(--border-strong)] lg:col-span-5">
            <VinylSleeve
              palette={FEATURED_ARTIST.palette}
              initials={FEATURED_ARTIST.initials}
              label={FEATURED_ARTIST.name}
              sublabel={FEATURED_ARTIST.meta}
              className="aspect-[4/4.3] w-full"
            />
            <div className="mt-5 flex flex-wrap items-center justify-between gap-2">
              <div>
                <h3 className="font-display text-2xl font-bold tracking-tight">
                  {FEATURED_ARTIST.name}
                </h3>
                <p className="mt-0.5 flex items-center gap-1.5 text-xs text-[var(--ink-secondary)]">
                  <MapPin className="h-3.5 w-3.5" aria-hidden="true" />
                  {FEATURED_ARTIST.location}
                </p>
              </div>
              <Badge variant="open">Available</Badge>
            </div>
            <p className="mt-3 text-sm leading-relaxed text-[var(--ink-secondary)]">
              {FEATURED_ARTIST.bio}
            </p>
            <WaveformStrip
              bars={FEATURED_ARTIST.waveform}
              progress={0.58}
              className="mt-5"
              accentClassName="bg-[#6ee7b7]"
            />
            <div className="mt-5 flex flex-wrap items-center gap-1.5">
              <Badge variant="mono">{FEATURED_ARTIST.role}</Badge>
              <Badge variant="mono">{FEATURED_ARTIST.mode}</Badge>
              {FEATURED_ARTIST.genres.map((g) => (
                <Badge key={g}>{g}</Badge>
              ))}
            </div>
          </article>

          {/* Right asymmetric column */}
          <div className="flex flex-col gap-7 lg:col-span-7">
            {/* 2. Panoramic Open Call Banner */}
            <article className="group relative overflow-hidden rounded-[24px] border border-[var(--border)] bg-[var(--surface)] p-6 transition-colors hover:border-[var(--border-strong)] sm:p-7">
              <div className="flex flex-col gap-6 sm:flex-row sm:items-center">
                <VinylSleeve
                  palette={FEATURED_CALL.palette}
                  initials="VG"
                  sublabel={FEATURED_CALL.bpm}
                  showDisc={false}
                  className="aspect-square w-28 shrink-0 sm:w-36"
                />
                <div className="min-w-0 flex-1">
                  <div className="flex flex-wrap items-center gap-2">
                    <Badge variant="open">Open Call</Badge>
                    <span className="font-mono text-[11px] text-[var(--ink-muted)]">
                      {FEATURED_CALL.host}
                    </span>
                  </div>
                  <h3 className="font-display mt-2.5 text-2xl font-bold tracking-tight">
                    {FEATURED_CALL.title}
                  </h3>
                  <p className="mt-2 text-sm leading-relaxed text-[var(--ink-secondary)]">
                    {FEATURED_CALL.blurb}
                  </p>
                </div>
              </div>

              <WaveformStrip
                bars={FEATURED_CALL.waveform}
                progress={0.35}
                className="mt-6 h-10"
                accentClassName="bg-[#8ab4f8]"
              />

              <div className="mt-5 flex flex-wrap items-center justify-between gap-3 border-t border-[var(--border)] pt-4">
                <div className="flex flex-wrap gap-2">
                  {FEATURED_CALL.openSpots.map((spot) => (
                    <Badge
                      key={spot.role}
                      variant={spot.status === "OPEN" ? "pending" : "mono"}
                    >
                      {spot.role} · {spot.note}
                    </Badge>
                  ))}
                </div>
                <span className="font-mono text-[11px] text-[var(--ink-muted)]">
                  {FEATURED_CALL.genre} · {FEATURED_CALL.mode}
                </span>
              </div>
            </article>

            {/* 3. Spontaneous tilted pull-quote slip + square vinyl crate card */}
            <div className="grid grid-cols-1 items-center gap-7 sm:grid-cols-12">
              <blockquote className="rounded-[20px] border border-dashed border-[var(--border-strong)] bg-[var(--bg-elevated)] p-6 sm:col-span-7 sm:-rotate-[1.2deg]">
                <TapeStamp className="mb-4">Session Note · 02:14 AM</TapeStamp>
                <p className="font-display text-xl leading-snug font-medium tracking-tight text-[var(--ink)]">
                  &ldquo;Half our best songs started with a drummer in Berlin
                  replying to a rough bassline uploaded at midnight.&rdquo;
                </p>
                <footer className="mt-4 font-mono text-[11px] uppercase tracking-[0.08em] text-[var(--ink-muted)]">
                  — Overheard in Velvet Groove Room
                </footer>
              </blockquote>

              <article className="group rounded-[22px] border border-[var(--border)] bg-[var(--surface)] p-4 transition-colors hover:border-[var(--border-strong)] sm:col-span-5">
                <VinylSleeve
                  palette={leo.palette}
                  initials={leo.initials}
                  label={leo.name}
                  sublabel={leo.meta}
                  showDisc={false}
                  className="aspect-square w-full"
                />
                <div className="mt-3.5 flex items-center justify-between gap-2">
                  <span className="font-mono text-[10px] uppercase tracking-[0.08em] text-[var(--ink-muted)]">
                    {leo.role}
                  </span>
                  <span className="text-xs text-[var(--ink-secondary)]">
                    Berlin
                  </span>
                </div>
                <p className="mt-1.5 text-xs leading-relaxed text-[var(--ink-secondary)]">
                  {leo.bio}
                </p>
              </article>
            </div>
          </div>
        </div>

        {/* 4. Offset Conversational AI Scout Capsule (intentional breathing room) */}
        <div className="mt-12 grid grid-cols-1 lg:grid-cols-12">
          <Link
            href="/ai-match"
            className="group relative flex flex-col justify-between gap-5 overflow-hidden rounded-[26px] border border-[var(--border-strong)] bg-[var(--bg-elevated)] p-6 transition-all duration-200 hover:border-[var(--ring)] sm:flex-row sm:items-center sm:p-8 lg:col-span-10 lg:col-start-2"
          >
            <div className="min-w-0">
              <div className="flex flex-wrap items-center gap-2">
                <Badge variant="solid">
                  <Sparkles className="h-3 w-3" aria-hidden="true" />
                  AI Match
                </Badge>
                <span className="font-mono text-[11px] text-[var(--ink-muted)]">
                  Read-only scout · Grounded in live profiles
                </span>
              </div>
              <p className="font-display mt-3 text-xl font-medium tracking-tight text-[var(--ink)] sm:text-2xl">
                &ldquo;Find an advanced remote Neo-Soul bassist in Toronto or
                open sessions looking for one&rdquo;
              </p>
            </div>
            <span className="inline-flex h-12 w-12 shrink-0 items-center justify-center rounded-full bg-[var(--ink)] text-[var(--bg)] transition-transform duration-200 group-hover:scale-105 group-hover:rotate-12">
              <ArrowUpRight className="h-5 w-5" aria-hidden="true" />
            </span>
          </Link>
        </div>

        {/* 5. Asymmetric Closing Pair with deliberate open canvas */}
        <div className="mt-14 grid grid-cols-1 gap-7 lg:grid-cols-12 lg:items-start">
          <article className="group flex flex-col gap-5 rounded-[24px] border border-[var(--border)] bg-[var(--surface)] p-5 transition-colors hover:border-[var(--border-strong)] sm:flex-row sm:items-center lg:col-span-6">
            <VinylSleeve
              palette={priya.palette}
              initials={priya.initials}
              sublabel={priya.meta}
              showDisc={false}
              className="aspect-[4/3] w-full shrink-0 sm:w-44"
            />
            <div className="min-w-0">
              <Badge variant="mono">{priya.role}</Badge>
              <h3 className="font-display mt-2 text-xl font-bold tracking-tight">
                {priya.name}
              </h3>
              <p className="mt-1 text-xs text-[var(--ink-muted)]">
                {priya.location}
              </p>
              <p className="mt-2.5 text-sm leading-relaxed text-[var(--ink-secondary)]">
                {priya.bio}
              </p>
            </div>
          </article>

          <article className="group rounded-[24px] border border-[var(--border)] bg-[var(--surface)] p-5 transition-colors hover:border-[var(--border-strong)] lg:col-span-4 lg:col-start-9 lg:mt-10 lg:rotate-[1deg]">
            <div className="flex items-start justify-between gap-3">
              <div>
                <Badge variant="pending">Vocalist · 1 spot</Badge>
                <h3 className="font-display mt-2.5 text-lg font-bold tracking-tight">
                  {VOCAL_CALL.title}
                </h3>
                <p className="mt-0.5 font-mono text-[11px] text-[var(--ink-muted)]">
                  {VOCAL_CALL.genre} · {VOCAL_CALL.bpm}
                </p>
              </div>
              <Disc3
                className="h-6 w-6 shrink-0 text-[var(--ink-muted)] transition-transform duration-500 group-hover:rotate-180"
                aria-hidden="true"
              />
            </div>
            <p className="mt-3 text-xs leading-relaxed text-[var(--ink-secondary)]">
              {VOCAL_CALL.blurb}
            </p>
            <WaveformStrip
              bars={VOCAL_CALL.waveform}
              progress={0.62}
              className="mt-4 h-7"
              accentClassName="bg-[#fda4af]"
            />
          </article>
        </div>
      </section>
    </div>
  );
}
