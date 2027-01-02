import type { SleevePalette } from "@/components/music/vinyl-art";

const PALETTES: SleevePalette[] = [
  "emerald",
  "midnight",
  "amber",
  "plum",
  "coral",
  "slate",
];

/** Deterministically maps a UUID/string to a cohesive JamBridge sleeve palette. */
export function pickSleevePalette(seed: string): SleevePalette {
  let hash = 0;
  for (let i = 0; i < seed.length; i++) {
    hash = (hash * 31 + seed.charCodeAt(i)) >>> 0;
  }
  return PALETTES[hash % PALETTES.length];
}

export function getInitials(name: string): string {
  const parts = name
    .trim()
    .split(/\s+/)
    .filter(Boolean);
  if (parts.length === 0) return "JB";
  if (parts.length === 1) return parts[0].slice(0, 2).toUpperCase();
  return (parts[0][0] + parts[parts.length - 1][0]).toUpperCase();
}

export function formatEnumLabel(value: string): string {
  return value
    .replace(/_/g, " ")
    .toLowerCase()
    .replace(/\b\w/g, (ch) => ch.toUpperCase());
}

/** Generates a deterministic waveform bar array per profile/opportunity ID. */
export function buildWaveformFromSeed(seed: string, count = 28): number[] {
  const bars: number[] = [];
  let h = 2166136261;
  for (let i = 0; i < seed.length; i++) {
    h ^= seed.charCodeAt(i);
    h = Math.imul(h, 16777619);
  }
  for (let i = 0; i < count; i++) {
    h ^= i * 17 + 13;
    h = Math.imul(h, 16777619);
    const pct = 22 + (Math.abs(h) % 72);
    bars.push(pct);
  }
  return bars;
}

export function formatLocation(
  city?: string | null,
  country?: string | null
): string | null {
  const c = city?.trim();
  const co = country?.trim();
  if (c && co) return `${c}, ${co}`;
  return c || co || null;
}

export const EXPERIENCE_LEVELS = [
  "BEGINNER",
  "INTERMEDIATE",
  "ADVANCED",
  "PROFESSIONAL",
] as const;

export const COLLABORATION_MODES = ["REMOTE", "ONSITE", "HYBRID"] as const;

export const ROLE_SUGGESTIONS = [
  "VOCALIST",
  "GUITARIST",
  "BASSIST",
  "DRUMMER",
  "KEYBOARDIST",
  "PRODUCER",
  "SONGWRITER",
  "ENGINEER",
  "DJ",
  "SAXOPHONIST",
] as const;

export const GENRE_SUGGESTIONS = [
  "Neo-Soul",
  "Jazz",
  "Indie Rock",
  "Hip-Hop",
  "Alt R&B",
  "Funk",
  "Electronic",
  "Lo-Fi",
  "Pop",
  "Ambient",
] as const;

export const SKILL_SUGGESTIONS = [
  "Ableton Live",
  "Logic Pro",
  "Mixing",
  "Mastering",
  "Slap Bass",
  "Fingerstyle",
  "Analog Synth",
  "Harmony",
  "Sight Reading",
  "Sound Design",
] as const;
