import type { SleevePalette } from "@/components/music/vinyl-art";

export interface ShowcaseArtist {
  id: string;
  name: string;
  initials: string;
  location: string;
  role: string;
  genres: string[];
  level: string;
  mode: string;
  bio: string;
  palette: SleevePalette;
  waveform: number[];
  meta: string;
}

export interface ShowcaseCall {
  id: string;
  title: string;
  host: string;
  genre: string;
  mode: string;
  location: string;
  openSpots: { role: string; status: "OPEN" | "FILLED"; note: string }[];
  blurb: string;
  palette: SleevePalette;
  bpm: string;
  waveform: number[];
}

export const MARQUEE_TAGS = [
  "NEO-SOUL",
  "BASSIST",
  "94 BPM",
  "DRUMMER",
  "ANALOG SYNTH",
  "REMOTE SESSIONS",
  "INDIE ROCK",
  "F# MINOR",
  "VOCALIST",
  "JAZZ FUSION",
  "ABLETON LIVE",
  "TAPE MIXING",
  "LO-FI",
  "PRODUCER",
] as const;

export const FEATURED_ARTIST: ShowcaseArtist = {
  id: "maya-bass",
  name: "Maya Bass",
  initials: "MB",
  location: "Toronto, Canada",
  role: "BASSIST · PRODUCER",
  genres: ["Neo-Soul", "Future Funk"],
  level: "ADVANCED",
  mode: "REMOTE",
  bio: "Fingerstyle pocket basslines, warm flatwound tone, and late-night Ableton sketches looking for drummers who leave space in the groove.",
  palette: "emerald",
  meta: "SIDE A · 92 BPM · D MIN",
  waveform: [22, 46, 70, 58, 86, 94, 62, 40, 78, 92, 64, 48, 82, 54, 34, 72, 90, 58, 42, 66, 38, 76, 54, 30],
};

export const FEATURED_CALL: ShowcaseCall = {
  id: "velvet-groove",
  title: "Velvet Groove EP Sessions",
  host: "Hosted by Devon K.",
  genre: "Neo-Soul",
  mode: "REMOTE",
  location: "Austin / Worldwide",
  blurb: "Four-track instrumental EP built around live Rhodes chords and dusty snare pockets. Looking for one expressive bassist to lock in track 3 and track 4.",
  palette: "midnight",
  bpm: "96 BPM",
  openSpots: [
    { role: "BASSIST", status: "OPEN", note: "1 spot left" },
    { role: "DRUMMER", status: "FILLED", note: "Filled" },
  ],
  waveform: [18, 32, 68, 88, 74, 52, 94, 80, 44, 62, 90, 72, 50, 38, 76, 86, 58, 42, 68, 92, 74, 46, 34, 60, 48, 28, 54, 36, 70, 44],
};

export const CRATE_ARTISTS: ShowcaseArtist[] = [
  {
    id: "leo-drums",
    name: "Leo Drums",
    initials: "LD",
    location: "Berlin, Germany",
    role: "DRUMMER",
    genres: ["Jazz", "Broken Beat"],
    level: "PROFESSIONAL",
    mode: "HYBRID",
    bio: "Acoustic kit recorded through ribbon mics in Neukölln.",
    palette: "amber",
    meta: "118 BPM · SWING",
    waveform: [30, 82, 44, 92, 36, 78, 54, 88, 40, 64, 90, 46, 72, 34, 84, 52],
  },
  {
    id: "priya-keys",
    name: "Priya Keys",
    initials: "PK",
    location: "London, UK",
    role: "KEYBOARDIST",
    genres: ["Alt R&B", "Ambient"],
    level: "ADVANCED",
    mode: "REMOTE",
    bio: "Rhodes voicings, Juno pads, and cinematic bridge harmonies built for vocalists and beatmakers trading stems across time zones.",
    palette: "plum",
    meta: "78 BPM · Eb MAJ",
    waveform: [24, 36, 48, 62, 76, 68, 54, 42, 58, 74, 86, 70, 56, 46, 64, 52, 38, 30, 44, 60],
  },
];

export const VOCAL_CALL: ShowcaseCall = {
  id: "midnight-tape",
  title: "Midnight Tape — Vocal Cut",
  host: "Hosted by Kenji M.",
  genre: "Lo-Fi / Soul",
  mode: "REMOTE",
  location: "Tokyo / Worldwide",
  blurb: "Need an intimate topline vocal over a finished Rhodes & SP-404 loop.",
  palette: "coral",
  bpm: "84 BPM",
  openSpots: [{ role: "VOCALIST", status: "OPEN", note: "1 spot left" }],
  waveform: [22, 42, 58, 46, 70, 62, 38, 54, 78, 64, 48, 34, 60, 44, 28, 36],
};
