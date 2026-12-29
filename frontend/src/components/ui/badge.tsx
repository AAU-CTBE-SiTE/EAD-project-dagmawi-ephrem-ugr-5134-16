import * as React from "react";
import { cva, type VariantProps } from "class-variance-authority";
import { cn } from "@/lib/utils";

const badgeVariants = cva(
  "inline-flex items-center gap-1.5 rounded-full px-2.5 py-0.5 text-[11px] font-medium tracking-wide transition-colors",
  {
    variants: {
      variant: {
        default:
          "bg-[var(--surface-soft)] text-[var(--ink-secondary)] border border-[var(--border)]",
        mono: "font-mono uppercase tracking-[0.06em] bg-[var(--surface-soft)] text-[var(--ink-secondary)] border border-[var(--border)]",
        solid: "bg-[var(--ink)] text-[var(--bg)] font-mono uppercase tracking-[0.06em]",
        open: "bg-[var(--status-open-bg)] text-[var(--status-open-fg)] border border-[var(--status-open-border)] font-mono uppercase tracking-[0.06em]",
        pending:
          "bg-[var(--status-pending-bg)] text-[var(--status-pending-fg)] border border-[var(--status-pending-border)] font-mono uppercase tracking-[0.06em]",
        closed:
          "bg-[var(--status-closed-bg)] text-[var(--status-closed-fg)] border border-[var(--status-closed-border)] font-mono uppercase tracking-[0.06em]",
      },
    },
    defaultVariants: {
      variant: "default",
    },
  }
);

export interface BadgeProps
  extends React.HTMLAttributes<HTMLSpanElement>,
    VariantProps<typeof badgeVariants> {}

export function Badge({ className, variant, ...props }: BadgeProps) {
  return (
    <span className={cn(badgeVariants({ variant }), className)} {...props} />
  );
}
