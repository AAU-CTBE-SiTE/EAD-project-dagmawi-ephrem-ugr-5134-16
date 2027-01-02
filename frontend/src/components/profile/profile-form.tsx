"use client";

import { zodResolver } from "@hookform/resolvers/zod";
import { AlertCircle, Eye, EyeOff, Loader2, Save } from "lucide-react";
import * as React from "react";
import { Controller, useForm } from "react-hook-form";
import { z } from "zod";
import { TapeStamp, VinylSleeve } from "@/components/music/vinyl-art";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Textarea } from "@/components/ui/textarea";
import { ApiError } from "@/lib/api-client";
import { applyApiErrorsToForm } from "@/lib/form-helpers";
import {
  COLLABORATION_MODES,
  EXPERIENCE_LEVELS,
  GENRE_SUGGESTIONS,
  ROLE_SUGGESTIONS,
  SKILL_SUGGESTIONS,
  formatEnumLabel,
  formatLocation,
  getInitials,
  pickSleevePalette,
} from "@/lib/palette";
import type { UpsertProfilePayload } from "@/lib/profile-api";
import type { MusicianProfile } from "@/lib/types";
import { cn } from "@/lib/utils";
import { TagInput } from "./tag-input";

const profileSchema = z.object({
  displayName: z
    .string()
    .trim()
    .min(1, "Display name is required")
    .max(120, "Display name must be at most 120 characters"),
  bio: z
    .string()
    .max(2000, "Bio must be at most 2000 characters")
    .optional(),
  experienceLevel: z.enum(EXPERIENCE_LEVELS),
  collaborationMode: z.enum(COLLABORATION_MODES),
  city: z.string().max(120, "City must be at most 120 characters").optional(),
  country: z
    .string()
    .max(120, "Country must be at most 120 characters")
    .optional(),
  discoverable: z.boolean(),
  musicalRoles: z
    .array(z.string().trim().min(1).max(80))
    .min(1, "Add at least one musical role")
    .max(15, "At most 15 musical roles are allowed"),
  genres: z
    .array(z.string().trim().min(1).max(80))
    .max(20, "At most 20 genres are allowed"),
  skills: z
    .array(z.string().trim().min(1).max(100))
    .max(30, "At most 30 skills are allowed"),
});

type ProfileFormValues = z.infer<typeof profileSchema>;

interface ProfileFormProps {
  initialProfile?: MusicianProfile | null;
  previewSeed?: string;
  showLivePreview?: boolean;
  submitLabel: string;
  onSubmitPayload: (payload: UpsertProfilePayload) => Promise<void>;
  onCancel?: () => void;
}

export function ProfileForm({
  initialProfile,
  previewSeed = "jambridge-artist",
  showLivePreview = false,
  submitLabel,
  onSubmitPayload,
  onCancel,
}: ProfileFormProps) {
  const [serverError, setServerError] = React.useState<string | null>(null);

  const {
    register,
    control,
    handleSubmit,
    watch,
    setError,
    formState: { errors, isSubmitting },
  } = useForm<ProfileFormValues>({
    resolver: zodResolver(profileSchema),
    mode: "onBlur",
    reValidateMode: "onChange",
    defaultValues: {
      displayName: initialProfile?.displayName ?? "",
      bio: initialProfile?.bio ?? "",
      experienceLevel: initialProfile?.experienceLevel ?? "INTERMEDIATE",
      collaborationMode: initialProfile?.collaborationMode ?? "REMOTE",
      city: initialProfile?.city ?? "",
      country: initialProfile?.country ?? "",
      discoverable: initialProfile?.discoverable ?? true,
      musicalRoles: initialProfile?.musicalRoles ?? [],
      genres: initialProfile?.genres ?? [],
      skills: initialProfile?.skills ?? [],
    },
  });

  const watched = watch();
  const palette = pickSleevePalette(
    initialProfile?.userId || watched.displayName || previewSeed
  );
  const previewName = watched.displayName?.trim() || "Your Artist Name";
  const previewLocation = formatLocation(watched.city, watched.country);

  const onSubmit = async (values: ProfileFormValues) => {
    setServerError(null);
    const payload: UpsertProfilePayload = {
      displayName: values.displayName.trim(),
      bio: values.bio?.trim() || null,
      experienceLevel: values.experienceLevel,
      collaborationMode: values.collaborationMode,
      city: values.city?.trim() || null,
      country: values.country?.trim() || null,
      discoverable: values.discoverable,
      musicalRoles: values.musicalRoles,
      genres: values.genres,
      skills: values.skills,
    };

    try {
      await onSubmitPayload(payload);
    } catch (error) {
      const mapped = applyApiErrorsToForm(error, setError);
      if (!mapped) {
        setServerError(
          error instanceof ApiError
            ? error.message
            : "Could not save your profile right now."
        );
      }
    }
  };

  const formContent = (
    <form
      noValidate
      onSubmit={handleSubmit(onSubmit)}
      className="space-y-6"
    >
      {serverError && (
        <div
          role="alert"
          aria-live="polite"
          className="flex items-start gap-2.5 rounded-2xl border border-[var(--status-closed-border)] bg-[var(--status-closed-bg)] px-4 py-3 text-xs leading-relaxed text-[var(--status-closed-fg)]"
        >
          <AlertCircle className="mt-0.5 h-4 w-4 shrink-0" aria-hidden="true" />
          <span>{serverError}</span>
        </div>
      )}

      <div>
        <label
          htmlFor="profile-display-name"
          className="mb-1.5 block text-xs font-medium text-[var(--ink-secondary)]"
        >
          Display name <span aria-hidden="true" className="text-[var(--ink-muted)]">*</span>
        </label>
        <Input
          id="profile-display-name"
          placeholder="e.g., Maya Bass"
          maxLength={120}
          required
          aria-invalid={errors.displayName ? "true" : undefined}
          {...register("displayName")}
        />
        {errors.displayName && (
          <p role="alert" className="mt-1.5 text-xs text-[var(--status-closed-fg)]">
            {errors.displayName.message}
          </p>
        )}
      </div>

      <div>
        <div className="mb-1.5 flex items-baseline justify-between">
          <label
            htmlFor="profile-bio"
            className="text-xs font-medium text-[var(--ink-secondary)]"
          >
            Short bio / sound notes
          </label>
          <span className="font-mono text-[10px] text-[var(--ink-muted)]">
            {(watched.bio ?? "").length}/2000
          </span>
        </div>
        <Textarea
          id="profile-bio"
          placeholder="What do you play, what artists or moods excite you, and how do you like to collaborate?"
          maxLength={2000}
          aria-invalid={errors.bio ? "true" : undefined}
          {...register("bio")}
        />
        {errors.bio && (
          <p role="alert" className="mt-1.5 text-xs text-[var(--status-closed-fg)]">
            {errors.bio.message}
          </p>
        )}
      </div>

      {/* Radio pill groups (4 options & 3 options — visible single-choice scanning) */}
      <div className="grid grid-cols-1 gap-5 sm:grid-cols-2">
        <fieldset>
          <legend className="mb-2 text-xs font-medium text-[var(--ink-secondary)]">
            Experience level <span aria-hidden="true" className="text-[var(--ink-muted)]">*</span>
          </legend>
          <div className="flex flex-wrap gap-1.5">
            {EXPERIENCE_LEVELS.map((level) => {
              const active = watched.experienceLevel === level;
              return (
                <label
                  key={level}
                  className={cn(
                    "cursor-pointer rounded-full border px-3 py-1.5 font-mono text-[11px] uppercase tracking-[0.05em] transition-all",
                    active
                      ? "border-[var(--ink)] bg-[var(--ink)] text-[var(--bg)]"
                      : "border-[var(--border)] bg-[var(--surface-soft)] text-[var(--ink-secondary)] hover:border-[var(--border-strong)] hover:text-[var(--ink)]"
                  )}
                >
                  <input
                    type="radio"
                    value={level}
                    className="sr-only"
                    {...register("experienceLevel")}
                  />
                  {formatEnumLabel(level)}
                </label>
              );
            })}
          </div>
        </fieldset>

        <fieldset>
          <legend className="mb-2 text-xs font-medium text-[var(--ink-secondary)]">
            Collaboration mode <span aria-hidden="true" className="text-[var(--ink-muted)]">*</span>
          </legend>
          <div className="flex flex-wrap gap-1.5">
            {COLLABORATION_MODES.map((mode) => {
              const active = watched.collaborationMode === mode;
              return (
                <label
                  key={mode}
                  className={cn(
                    "cursor-pointer rounded-full border px-3 py-1.5 font-mono text-[11px] uppercase tracking-[0.05em] transition-all",
                    active
                      ? "border-[var(--ink)] bg-[var(--ink)] text-[var(--bg)]"
                      : "border-[var(--border)] bg-[var(--surface-soft)] text-[var(--ink-secondary)] hover:border-[var(--border-strong)] hover:text-[var(--ink)]"
                  )}
                >
                  <input
                    type="radio"
                    value={mode}
                    className="sr-only"
                    {...register("collaborationMode")}
                  />
                  {formatEnumLabel(mode)}
                </label>
              );
            })}
          </div>
        </fieldset>
      </div>

      <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
        <div>
          <label
            htmlFor="profile-city"
            className="mb-1.5 block text-xs font-medium text-[var(--ink-secondary)]"
          >
            City
          </label>
          <Input
            id="profile-city"
            placeholder="e.g., Toronto"
            maxLength={120}
            {...register("city")}
          />
        </div>
        <div>
          <label
            htmlFor="profile-country"
            className="mb-1.5 block text-xs font-medium text-[var(--ink-secondary)]"
          >
            Country
          </label>
          <Input
            id="profile-country"
            placeholder="e.g., Canada"
            maxLength={120}
            {...register("country")}
          />
        </div>
      </div>

      <Controller
        control={control}
        name="musicalRoles"
        render={({ field }) => (
          <TagInput
            id="profile-roles"
            label="Musical roles"
            values={field.value}
            onChange={field.onChange}
            suggestions={ROLE_SUGGESTIONS}
            placeholder="Add role (e.g., BASSIST)"
            helperText="Press Enter or comma to add. Roles are normalized uppercase for search."
            error={errors.musicalRoles?.message}
            maxItems={15}
            maxItemLength={80}
            uppercase
            required
          />
        )}
      />

      <Controller
        control={control}
        name="genres"
        render={({ field }) => (
          <TagInput
            id="profile-genres"
            label="Genres & sounds"
            values={field.value}
            onChange={field.onChange}
            suggestions={GENRE_SUGGESTIONS}
            placeholder="Add genre (e.g., Neo-Soul)"
            error={errors.genres?.message}
            maxItems={20}
            maxItemLength={80}
          />
        )}
      />

      <Controller
        control={control}
        name="skills"
        render={({ field }) => (
          <TagInput
            id="profile-skills"
            label="Skills, instruments & DAWs"
            values={field.value}
            onChange={field.onChange}
            suggestions={SKILL_SUGGESTIONS}
            placeholder="Add skill (e.g., Ableton Live)"
            error={errors.skills?.message}
            maxItems={30}
            maxItemLength={100}
          />
        )}
      />

      {/* Discoverability switch */}
      <Controller
        control={control}
        name="discoverable"
        render={({ field }) => (
          <div className="flex items-start justify-between gap-4 rounded-2xl border border-[var(--border)] bg-[var(--bg-elevated)] p-4">
            <div className="min-w-0">
              <div className="flex items-center gap-2 text-xs font-medium text-[var(--ink)]">
                {field.value ? (
                  <Eye className="h-3.5 w-3.5 text-[#6ee7b7]" aria-hidden="true" />
                ) : (
                  <EyeOff className="h-3.5 w-3.5 text-[var(--ink-muted)]" aria-hidden="true" />
                )}
                <span>Discoverable in Explore &amp; AI Match</span>
              </div>
              <p className="mt-1 text-[11px] leading-relaxed text-[var(--ink-muted)]">
                When off, other musicians see an unavailable record while you
                can always view and edit your own profile.
              </p>
            </div>
            <button
              type="button"
              role="switch"
              aria-checked={field.value}
              aria-label="Discoverable in Explore and AI Match"
              onClick={() => field.onChange(!field.value)}
              className={cn(
                "relative inline-flex h-6 w-11 shrink-0 cursor-pointer items-center rounded-full border transition-colors duration-150",
                field.value
                  ? "border-[var(--status-open-border)] bg-[var(--status-open-fg)]/80"
                  : "border-[var(--border-strong)] bg-[var(--surface-soft)]"
              )}
            >
              <span
                className={cn(
                  "inline-block h-4 w-4 rounded-full bg-[#141416] shadow transition-transform duration-150",
                  field.value ? "translate-x-6" : "translate-x-1"
                )}
              />
            </button>
          </div>
        )}
      />

      <div className="flex flex-wrap items-center justify-end gap-3 pt-2">
        {onCancel && (
          <Button type="button" variant="ghost" onClick={onCancel}>
            Cancel
          </Button>
        )}
        <Button type="submit" size="lg" disabled={isSubmitting}>
          {isSubmitting ? (
            <>
              <Loader2 className="h-4 w-4 animate-spin" aria-hidden="true" />
              Saving...
            </>
          ) : (
            <>
              <Save className="h-4 w-4" aria-hidden="true" />
              {submitLabel}
            </>
          )}
        </Button>
      </div>
    </form>
  );

  if (!showLivePreview) {
    return formContent;
  }

  return (
    <div className="grid grid-cols-1 items-start gap-10 lg:grid-cols-12">
      <div className="rounded-[28px] border border-[var(--border-strong)] bg-[var(--surface)] p-6 sm:p-8 lg:col-span-7">
        {formContent}
      </div>

      {/* Live collectible vinyl sleeve preview */}
      <aside className="lg:sticky lg:top-24 lg:col-span-5">
        <div className="rounded-[28px] border border-[var(--border)] bg-[var(--bg-elevated)] p-6">
          <div className="mb-4 flex items-center justify-between">
            <TapeStamp>Live Sleeve Preview</TapeStamp>
            <Badge variant={watched.discoverable ? "open" : "mono"}>
              {watched.discoverable ? "Public" : "Hidden"}
            </Badge>
          </div>

          <div className="group mx-auto max-w-[300px]">
            <VinylSleeve
              palette={palette}
              initials={getInitials(previewName)}
              label={previewName}
              sublabel={`${watched.collaborationMode} · ${watched.experienceLevel}`}
              className="aspect-square w-full"
            />
          </div>

          <div className="mt-6 text-center">
            <h2 className="font-display text-2xl font-bold tracking-tight">
              {previewName}
            </h2>
            <p className="mt-1 text-xs text-[var(--ink-secondary)]">
              {previewLocation || "Location optional"}
            </p>
            <p className="mt-3 text-xs leading-relaxed text-[var(--ink-muted)]">
              {watched.bio?.trim() ||
                "Your sound notes appear here once you write a short bio."}
            </p>
          </div>

          <div className="mt-5 flex flex-wrap justify-center gap-1.5">
            {watched.musicalRoles.length > 0 ? (
              watched.musicalRoles.slice(0, 4).map((role) => (
                <Badge key={role} variant="mono">
                  {role}
                </Badge>
              ))
            ) : (
              <Badge variant="mono">Add a role</Badge>
            )}
            {watched.genres.slice(0, 3).map((genre) => (
              <Badge key={genre}>{genre}</Badge>
            ))}
          </div>
        </div>
      </aside>
    </div>
  );
}
