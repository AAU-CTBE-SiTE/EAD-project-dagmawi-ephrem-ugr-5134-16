import * as React from "react";
import { cn } from "@/lib/utils";

export const Input = React.forwardRef<
  HTMLInputElement,
  React.InputHTMLAttributes<HTMLInputElement>
>(({ className, type = "text", ...props }, ref) => {
  return (
    <input
      ref={ref}
      type={type}
      className={cn(
        "flex h-11 w-full rounded-xl border border-[var(--border)] bg-[var(--surface-soft)] px-4 text-sm text-[var(--ink)] placeholder:text-[var(--ink-muted)] transition-colors duration-150",
        "hover:border-[var(--border-strong)]",
        "focus-visible:border-[var(--ring)] focus-visible:bg-[var(--bg-elevated)] focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-[var(--ring)]/30",
        "aria-[invalid=true]:border-[var(--status-closed-fg)] aria-[invalid=true]:focus-visible:ring-[var(--status-closed-fg)]/30",
        "disabled:cursor-not-allowed disabled:opacity-50",
        className
      )}
      {...props}
    />
  );
});
Input.displayName = "Input";
