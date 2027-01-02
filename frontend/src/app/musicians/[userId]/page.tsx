"use client";

import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { ArrowLeft, Disc3 } from "lucide-react";
import Link from "next/link";
import { useParams } from "next/navigation";
import { useAuth } from "@/components/auth/auth-context";
import { RequireAuth } from "@/components/auth/require-auth";
import { ProfileView } from "@/components/profile/profile-view";
import { Button } from "@/components/ui/button";
import { ApiError } from "@/lib/api-client";
import {
  type UpsertProfilePayload,
  getProfileByUserId,
  updateDiscoverability,
  updateMyProfile,
} from "@/lib/profile-api";

function PublicProfileContent() {
  const params = useParams<{ userId: string }>();
  const userId = params?.userId ?? "";
  const { user } = useAuth();
  const queryClient = useQueryClient();
  const isOwner = Boolean(user?.id && user.id === userId);

  const profileQuery = useQuery({
    queryKey: ["profile", userId],
    queryFn: () => getProfileByUserId(userId),
    enabled: Boolean(userId),
    retry: (failureCount, error) => {
      if (error instanceof ApiError && (error.status === 404 || error.status === 400)) {
        return false;
      }
      return failureCount < 1;
    },
  });

  const updateMutation = useMutation({
    mutationFn: (payload: UpsertProfilePayload) => updateMyProfile(payload),
    onSuccess: (updated) => {
      queryClient.setQueryData(["profile", userId], updated);
      queryClient.setQueryData(["profile", "me", user?.id], updated);
    },
  });

  const discoverabilityMutation = useMutation({
    mutationFn: (next: boolean) => updateDiscoverability(next),
    onSuccess: (updated) => {
      queryClient.setQueryData(["profile", userId], updated);
      queryClient.setQueryData(["profile", "me", user?.id], updated);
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
          Pulling record from crate...
        </p>
      </div>
    );
  }

  if (profileQuery.isError || !profileQuery.data) {
    const isNotFound =
      profileQuery.error instanceof ApiError && profileQuery.error.status === 404;
    return (
      <div className="mx-auto max-w-lg px-6 py-28 text-center">
        <p className="font-mono text-xs tracking-[0.16em] uppercase text-[var(--ink-muted)]">
          {isNotFound ? "Side B · Unavailable" : "Signal interrupted"}
        </p>
        <h1 className="font-display mt-3 text-3xl font-bold tracking-tight">
          {isNotFound
            ? "This artist page isn't on the shelf."
            : "Couldn't load this profile."}
        </h1>
        <p className="mt-3 text-sm text-[var(--ink-secondary)]">
          {isNotFound
            ? "The musician may not have published a profile yet, or they may have turned off discoverability."
            : profileQuery.error instanceof Error
              ? profileQuery.error.message
              : "Please try again in a moment."}
        </p>
        <Button asChild variant="secondary" className="mt-7">
          <Link href="/discover">
            <ArrowLeft className="h-4 w-4" aria-hidden="true" />
            Back to Explore
          </Link>
        </Button>
      </div>
    );
  }

  return (
    <ProfileView
      profile={profileQuery.data}
      isOwner={isOwner}
      onUpdateProfile={
        isOwner ? async (p) => { await updateMutation.mutateAsync(p); } : undefined
      }
      onToggleDiscoverability={
        isOwner ? async (n) => { await discoverabilityMutation.mutateAsync(n); } : undefined
      }
      isTogglingDiscoverability={discoverabilityMutation.isPending}
    />
  );
}

export default function MusicianProfilePage() {
  return (
    <RequireAuth>
      <PublicProfileContent />
    </RequireAuth>
  );
}
