"use client";

import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { AlertCircle, Disc3 } from "lucide-react";
import { useAuth } from "@/components/auth/auth-context";
import { RequireAuth } from "@/components/auth/require-auth";
import { TapeStamp } from "@/components/music/vinyl-art";
import { ProfileForm } from "@/components/profile/profile-form";
import { ProfileView } from "@/components/profile/profile-view";
import { Button } from "@/components/ui/button";
import { ApiError } from "@/lib/api-client";
import {
  type UpsertProfilePayload,
  createMyProfile,
  getMyProfile,
  updateDiscoverability,
  updateMyProfile,
} from "@/lib/profile-api";

function OwnerProfileStudio() {
  const { user } = useAuth();
  const queryClient = useQueryClient();

  const profileQuery = useQuery({
    queryKey: ["profile", "me", user?.id],
    queryFn: getMyProfile,
    enabled: Boolean(user?.id),
    retry: (failureCount, error) => {
      if (error instanceof ApiError && error.status === 404) return false;
      return failureCount < 1;
    },
  });

  const createMutation = useMutation({
    mutationFn: (payload: UpsertProfilePayload) => createMyProfile(payload),
    onSuccess: (created) => {
      queryClient.setQueryData(["profile", "me", user?.id], created);
      queryClient.setQueryData(["profile", created.userId], created);
    },
  });

  const updateMutation = useMutation({
    mutationFn: (payload: UpsertProfilePayload) => updateMyProfile(payload),
    onSuccess: (updated) => {
      queryClient.setQueryData(["profile", "me", user?.id], updated);
      queryClient.setQueryData(["profile", updated.userId], updated);
    },
  });

  const discoverabilityMutation = useMutation({
    mutationFn: (next: boolean) => updateDiscoverability(next),
    onSuccess: (updated) => {
      queryClient.setQueryData(["profile", "me", user?.id], updated);
      queryClient.setQueryData(["profile", updated.userId], updated);
    },
  });

  if (profileQuery.isLoading) {
    return (
      <div
        role="status"
        className="mx-auto flex min-h-[60dvh] max-w-[1280px] flex-col items-center justify-center gap-4 px-6 py-24"
      >
        <Disc3 className="h-9 w-9 animate-spin text-[var(--ink-muted)] [animation-duration:2.4s]" />
        <p className="font-mono text-xs tracking-[0.12em] uppercase text-[var(--ink-muted)]">
          Loading your artist sleeve...
        </p>
      </div>
    );
  }

  const isMissingProfile =
    profileQuery.error instanceof ApiError && profileQuery.error.status === 404;

  if (profileQuery.isError && !isMissingProfile) {
    return (
      <div className="mx-auto max-w-lg px-6 py-24 text-center">
        <span className="mx-auto mb-4 flex h-12 w-12 items-center justify-center rounded-full border border-[var(--status-closed-border)] bg-[var(--status-closed-bg)] text-[var(--status-closed-fg)]">
          <AlertCircle className="h-5 w-5" aria-hidden="true" />
        </span>
        <h1 className="font-display text-2xl font-bold tracking-tight">
          Couldn&apos;t load your profile
        </h1>
        <p className="mt-2 text-sm text-[var(--ink-secondary)]">
          {profileQuery.error instanceof Error
            ? profileQuery.error.message
            : "Please check that identity-service is reachable."}
        </p>
        <Button className="mt-6" onClick={() => profileQuery.refetch()}>
          Retry
        </Button>
      </div>
    );
  }

  if (isMissingProfile || !profileQuery.data) {
    return (
      <section className="mx-auto max-w-[1280px] px-5 pt-10 pb-20 sm:px-8 lg:pt-14">
        <div className="mb-10 max-w-2xl">
          <TapeStamp className="mb-4">First Press · Onboarding</TapeStamp>
          <h1 className="font-display text-4xl font-bold tracking-[-0.03em] sm:text-5xl">
            Press your artist card.
          </h1>
          <p className="mt-3 text-sm leading-relaxed text-[var(--ink-secondary)] sm:text-base">
            Tell other musicians what you play, the sounds you gravitate toward,
            and how you like to collaborate. Watch your sleeve update live on
            the right.
          </p>
        </div>

        <ProfileForm
          previewSeed={user?.id ?? "new-artist"}
          showLivePreview
          submitLabel="Publish artist page"
          onSubmitPayload={async (payload) => {
            await createMutation.mutateAsync(payload);
          }}
        />
      </section>
    );
  }

  return (
    <ProfileView
      profile={profileQuery.data}
      isOwner
      onUpdateProfile={async (payload) => {
        await updateMutation.mutateAsync(payload);
      }}
      onToggleDiscoverability={async (next) => {
        await discoverabilityMutation.mutateAsync(next);
      }}
      isTogglingDiscoverability={discoverabilityMutation.isPending}
    />
  );
}

export default function ProfilePage() {
  return (
    <RequireAuth>
      <OwnerProfileStudio />
    </RequireAuth>
  );
}
