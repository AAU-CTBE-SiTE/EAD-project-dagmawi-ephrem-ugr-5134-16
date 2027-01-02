import { apiClient } from "./api-client";
import type {
  CollaborationMode,
  ExperienceLevel,
  MusicianProfile,
} from "./types";

export interface UpsertProfilePayload {
  displayName: string;
  bio?: string | null;
  experienceLevel: ExperienceLevel;
  collaborationMode: CollaborationMode;
  city?: string | null;
  country?: string | null;
  discoverable?: boolean;
  musicalRoles: string[];
  genres: string[];
  skills: string[];
}

export async function getMyProfile(): Promise<MusicianProfile> {
  const { data } = await apiClient.get<MusicianProfile>("/api/v1/profiles/me");
  return data;
}

export async function createMyProfile(
  payload: UpsertProfilePayload
): Promise<MusicianProfile> {
  const { data } = await apiClient.post<MusicianProfile>(
    "/api/v1/profiles/me",
    payload
  );
  return data;
}

export async function updateMyProfile(
  payload: UpsertProfilePayload
): Promise<MusicianProfile> {
  const { data } = await apiClient.put<MusicianProfile>(
    "/api/v1/profiles/me",
    payload
  );
  return data;
}

export async function updateDiscoverability(
  discoverable: boolean
): Promise<MusicianProfile> {
  const { data } = await apiClient.patch<MusicianProfile>(
    "/api/v1/profiles/me/discoverability",
    { discoverable }
  );
  return data;
}

export async function getProfileByUserId(
  userId: string
): Promise<MusicianProfile> {
  const { data } = await apiClient.get<MusicianProfile>(
    `/api/v1/profiles/${encodeURIComponent(userId)}`
  );
  return data;
}
