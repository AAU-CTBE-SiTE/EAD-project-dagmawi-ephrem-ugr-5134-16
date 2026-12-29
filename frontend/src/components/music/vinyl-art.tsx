import * as React from "react";
import { cn } from "@/lib/utils";

export type SleevePalette =
  | "midnight"
  | "emerald"
  | "amber"
  | "plum"
  | "slate"
  | "coral";

const PALETTE_CLASSES: Record<SleevePalette, string> = {
  midnight:
    "bg-[radial-gradient(circle_at_22%_18%,#4f6d9a_0%,#1d293e_48%,#111622_100%)]",
  emerald:
    "bg-[radial-gradient(circle_at_78%_20%,#3c7b67_0%,#18352f_52%,#0f1a19_100%)]",
  amber:
    "bg-[radial-gradient(circle_at_30%_25%,#c2874b_0%,#5c3a23_55%,#1f1816_100%)]",
  plum:
    "bg-[radial-gradient(circle_at_70%_75%,#7d5a82_0%,#34243e_52%,#16121b_100%)]",
  slate:
    "bg-[radial-gradient(circle_at_15%_80%,#6b7280_0%,#2d3138_50%,#141518_100%)]",
  coral:
    "bg-[radial-gradient(circle_at_80%_25%,#b5655b_0%,#4b2929_55%,#1b1517_100%)]",
};

const LABEL_DOT_CLASSES: Record<SleevePalette, string> = {
  midnight: "bg-[#8ab4f8]",
  emerald: "bg-[#6ee7b7]",
  amber: "bg-[#f6b970]",
  plum: "bg-[#d8b4fe]",
  slate: "bg-[#d4d4d8]",
  coral: "bg-[#fda4af]",
};

interface VinylSleeveProps {
  palette: SleevePalette;
  initials?: string;
  label?: string;
  sublabel?: string;
  className?: string;
  showDisc?: boolean;
  children?: React.ReactNode;
}

/**
 * Tactile album-jacket artwork built purely with layered CSS gradients and SVG grooves
 * (zero external image URLs that can break). On hover inside a `.group`, the vinyl peeks out.
 */
export function VinylSleeve({
  palette,
  initials,
  label,
  sublabel,
  className,
  showDisc = true,
  children,
}: VinylSleeveProps) {
  return (
    <div className={cn("relative select-none", className)}>
      {showDisc && (
        <div
          aria-hidden="true"
          className="jb-vinyl-disc pointer-events-none absolute top-[6%] right-[4%] bottom-[6%] aspect-square rounded-full bg-[#101012] shadow-[0_12px_30px_rgba(0,0,0,0.48)] border border-white/10"
          style={{
            backgroundImage:
              "repeating-radial-gradient(circle at center, rgba(255,255,255,0.06) 0px, rgba(255,255,255,0.06) 1px, transparent 1px, transparent 4px)",
          }}
        >
          <div
            className={cn(
              "absolute inset-[34%] rounded-full border border-black/40 flex items-center justify-center",
              LABEL_DOT_CLASSES[palette]
            )}
          >
            <div className="h-2.5 w-2.5 rounded-full bg-[#141416]" />
          </div>
        </div>
      )}

      <div
        className={cn(
          "relative z-10 h-full w-full overflow-hidden rounded-[18px] border border-white/12 shadow-[0_18px_40px_-20px_rgba(0,0,0,0.65)]",
          PALETTE_CLASSES[palette]
        )}
      >
        {/* Subtle vinyl groove arc overlay */}
        <svg
          aria-hidden="true"
          viewBox="0 0 240 240"
          className="pointer-events-none absolute -right-12 -bottom-12 h-56 w-56 opacity-[0.14]"
        >
          <circle cx="120" cy="120" r="108" fill="none" stroke="white" strokeWidth="1" />
          <circle cx="120" cy="120" r="90" fill="none" stroke="white" strokeWidth="0.8" />
          <circle cx="120" cy="120" r="72" fill="none" stroke="white" strokeWidth="0.8" />
          <circle cx="120" cy="120" r="54" fill="none" stroke="white" strokeWidth="0.8" />
          <circle cx="120" cy="120" r="36" fill="none" stroke="white" strokeWidth="0.8" />
        </svg>

        {/* Subtle matte sheen */}
        <div
          aria-hidden="true"
          className="pointer-events-none absolute inset-0 bg-[linear-gradient(135deg,rgba(255,255,255,0.14)_0%,transparent_42%,rgba(0,0,0,0.28)_100%)]"
        />

        {initials && (
          <span
            aria-hidden="true"
            className="font-display pointer-events-none absolute top-4 left-4 text-[clamp(2rem,5vw,3.2rem)] leading-none font-bold tracking-tight text-white/20"
          >
            {initials}
          </span>
        )}

        {(label || sublabel) && (
          <div className="relative z-10 flex h-full flex-col justify-end p-4 text-white">
            {label && (
              <p className="font-display text-base leading-tight font-semibold tracking-tight drop-shadow-sm">
                {label}
              </p>
            )}
            {sublabel && (
              <p className="mt-1 font-mono text-[10px] tracking-[0.08em] uppercase text-white/75">
                {sublabel}
              </p>
            )}
          </div>
        )}

        {children}
      </div>
    </div>
  );
}

const DEFAULT_BARS = [
  24, 52, 38, 76, 60, 44, 88, 95, 62, 48, 72, 58, 34, 82, 68, 42, 92, 74, 50,
  64, 36, 78, 56, 30, 68, 44, 84, 52,
];

interface WaveformStripProps {
  bars?: number[];
  progress?: number; // 0..1
  className?: string;
  accentClassName?: string;
}

/**
 * SoundCloud-inspired vector waveform strip rendered inline with zero canvas overhead.
 */
export function WaveformStrip({
  bars = DEFAULT_BARS,
  progress = 0.42,
  className,
  accentClassName = "bg-[var(--ink)]",
}: WaveformStripProps) {
  const activeCount = Math.round(bars.length * progress);
  return (
    <div
      aria-hidden="true"
      className={cn("flex h-9 items-center gap-[3px]", className)}
    >
      {bars.map((height, idx) => (
        <span
          key={idx}
          style={{ height: `${Math.max(16, Math.min(100, height))}%` }}
          className={cn(
            "w-[3px] flex-1 rounded-full transition-opacity duration-200",
            idx < activeCount
              ? accentClassName
              : "bg-[var(--ink-muted)]/30"
          )}
        />
      ))}
    </div>
  );
}

export function TapeStamp({
  children,
  className,
}: {
  children: React.ReactNode;
  className?: string;
}) {
  return (
    <span
      className={cn(
        "inline-flex items-center gap-1.5 rounded-sm border border-[var(--border-strong)] bg-[var(--surface-soft)] px-2 py-0.5 font-mono text-[10px] tracking-[0.12em] uppercase text-[var(--ink-secondary)]",
        className
      )}
    >
      {children}
    </span>
  );
}
