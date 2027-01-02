"use client";

import { Plus, X } from "lucide-react";
import * as React from "react";
import { cn } from "@/lib/utils";

interface TagInputProps {
  id: string;
  label: string;
  values: string[];
  onChange: (next: string[]) => void;
  suggestions?: readonly string[];
  placeholder?: string;
  helperText?: string;
  error?: string;
  maxItems: number;
  maxItemLength: number;
  uppercase?: boolean;
  required?: boolean;
}

export function TagInput({
  id,
  label,
  values,
  onChange,
  suggestions = [],
  placeholder = "Type and press Enter",
  helperText,
  error,
  maxItems,
  maxItemLength,
  uppercase = false,
  required = false,
}: TagInputProps) {
  const [draft, setDraft] = React.useState("");

  const addTag = (raw: string) => {
    const cleaned = raw.trim().slice(0, maxItemLength);
    if (!cleaned) return;
    const formatted = uppercase ? cleaned.toUpperCase() : cleaned;
    const lower = formatted.toLowerCase();
    if (values.length >= maxItems) return;
    if (values.some((v) => v.toLowerCase() === lower)) {
      setDraft("");
      return;
    }
    onChange([...values, formatted]);
    setDraft("");
  };

  const removeTag = (target: string) => {
    onChange(values.filter((v) => v !== target));
  };

  const handleKeyDown = (event: React.KeyboardEvent<HTMLInputElement>) => {
    if (event.nativeEvent.isComposing) return;
    if (event.key === "Enter" || event.key === ",") {
      event.preventDefault();
      addTag(draft);
    } else if (event.key === "Backspace" && !draft && values.length > 0) {
      removeTag(values[values.length - 1]);
    }
  };

  const unusedSuggestions = suggestions.filter(
    (s) => !values.some((v) => v.toLowerCase() === s.toLowerCase())
  );

  const errorId = `${id}-error`;
  const helpId = `${id}-help`;

  return (
    <div>
      <div className="mb-1.5 flex items-baseline justify-between gap-2">
        <label
          htmlFor={id}
          className="text-xs font-medium text-[var(--ink-secondary)]"
        >
          {label}{" "}
          {required && (
            <span aria-hidden="true" className="text-[var(--ink-muted)]">
              *
            </span>
          )}
        </label>
        <span className="font-mono text-[10px] text-[var(--ink-muted)]">
          {values.length}/{maxItems}
        </span>
      </div>

      <div
        className={cn(
          "flex min-h-11 flex-wrap items-center gap-1.5 rounded-2xl border bg-[var(--surface-soft)] px-3 py-2 transition-colors",
          error
            ? "border-[var(--status-closed-fg)]"
            : "border-[var(--border)] focus-within:border-[var(--ring)] focus-within:bg-[var(--bg-elevated)]"
        )}
      >
        {values.map((tag) => (
          <span
            key={tag}
            className="inline-flex items-center gap-1 rounded-full border border-[var(--border-strong)] bg-[var(--surface)] px-2.5 py-0.5 text-xs font-medium text-[var(--ink)]"
          >
            <span className={uppercase ? "font-mono text-[11px]" : undefined}>
              {tag}
            </span>
            <button
              type="button"
              onClick={() => removeTag(tag)}
              aria-label={`Remove ${tag}`}
              className="cursor-pointer rounded-full p-0.5 text-[var(--ink-muted)] transition-colors hover:text-[var(--ink)]"
            >
              <X className="h-3 w-3" aria-hidden="true" />
            </button>
          </span>
        ))}

        {values.length < maxItems && (
          <div className="flex min-w-[140px] flex-1 items-center gap-1">
            <input
              id={id}
              type="text"
              value={draft}
              onChange={(e) => setDraft(e.target.value)}
              onKeyDown={handleKeyDown}
              onBlur={() => {
                if (draft.trim()) addTag(draft);
              }}
              placeholder={values.length === 0 ? placeholder : "Add another..."}
              maxLength={maxItemLength}
              aria-invalid={error ? "true" : undefined}
              aria-describedby={
                error ? `${helpId} ${errorId}` : helperText ? helpId : undefined
              }
              className="w-full bg-transparent px-1 py-0.5 text-sm text-[var(--ink)] placeholder:text-[var(--ink-muted)] focus:outline-none"
            />
            {draft.trim() && (
              <button
                type="button"
                onClick={() => addTag(draft)}
                aria-label={`Add ${draft.trim()}`}
                className="inline-flex h-6 w-6 shrink-0 cursor-pointer items-center justify-center rounded-full bg-[var(--ink)] text-[var(--bg)]"
              >
                <Plus className="h-3.5 w-3.5" aria-hidden="true" />
              </button>
            )}
          </div>
        )}
      </div>

      {helperText && (
        <p id={helpId} className="mt-1.5 text-[11px] text-[var(--ink-muted)]">
          {helperText}
        </p>
      )}

      {error && (
        <p
          id={errorId}
          role="alert"
          className="mt-1 text-xs text-[var(--status-closed-fg)]"
        >
          {error}
        </p>
      )}

      {unusedSuggestions.length > 0 && values.length < maxItems && (
        <div className="mt-2 flex flex-wrap gap-1.5">
          {unusedSuggestions.slice(0, 7).map((suggestion) => (
            <button
              key={suggestion}
              type="button"
              onClick={() => addTag(suggestion)}
              className="inline-flex cursor-pointer items-center gap-1 rounded-full border border-dashed border-[var(--border-strong)] px-2.5 py-0.5 text-[11px] text-[var(--ink-secondary)] transition-colors hover:border-[var(--ink)] hover:text-[var(--ink)]"
            >
              <Plus className="h-2.5 w-2.5" aria-hidden="true" />
              <span className={uppercase ? "font-mono text-[10px]" : undefined}>
                {suggestion}
              </span>
            </button>
          ))}
        </div>
      )}
    </div>
  );
}
