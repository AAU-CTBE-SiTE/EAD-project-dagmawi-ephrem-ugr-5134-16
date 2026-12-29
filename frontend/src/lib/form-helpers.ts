import type { FieldValues, Path, UseFormSetError } from "react-hook-form";
import { z } from "zod";
import { ApiError } from "./api-client";

const utf8Encoder = new TextEncoder();

/** Matches identity-service's explicit 72 UTF-8 byte BCrypt ceiling. */
export function hasValidBcryptByteLength(value: string): boolean {
  return utf8Encoder.encode(value).length <= 72;
}

export const emailSchema = z
  .string()
  .trim()
  .min(1, "Email is required")
  .email("Enter a valid email address");

export const passwordSchema = z
  .string()
  .min(8, "Password must be at least 8 characters")
  .refine(
    hasValidBcryptByteLength,
    "Password must be 72 UTF-8 bytes or fewer"
  );

/**
 * Splits a comma-separated tag input into a trimmed, deduplicated array.
 */
export function parseTagList(raw: string): string[] {
  const seen = new Set<string>();
  const out: string[] = [];
  for (const part of raw.split(",")) {
    const cleaned = part.trim();
    if (!cleaned) continue;
    const key = cleaned.toLowerCase();
    if (!seen.has(key)) {
      seen.add(key);
      out.push(cleaned);
    }
  }
  return out;
}

/**
 * Maps RFC 7807 ProblemDetail field errors onto React Hook Form fields.
 * Returns true if at least one field error was applied.
 */
export function applyApiErrorsToForm<T extends FieldValues>(
  error: unknown,
  setError: UseFormSetError<T>
): boolean {
  if (!(error instanceof ApiError)) {
    return false;
  }
  const entries = Object.entries(error.fieldErrors);
  if (entries.length === 0) {
    return false;
  }
  for (const [field, message] of entries) {
    setError(field as Path<T>, { type: "server", message });
  }
  return true;
}
