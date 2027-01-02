import { apiClient } from "./api-client";
import type {
  CollaborationMode,
  ExperienceLevel,
  MusicianProfile,
  Opportunity,
  OpportunityStatus,
  PagedResponse,
} from "./types";

export interface MusicianSearchParams {
  q?: string;
  roles?: string[];
  genres?: string[];
  skills?: string[];
  experienceLevel?: ExperienceLevel;
  collaborationMode?: CollaborationMode;
  city?: string;
  country?: string;
  page?: number;
  size?: number;
  sortBy?: "newest" | "name";
}

export interface OpportunitySearchParams {
  q?: string;
  roles?: string[];
  genre?: string;
  experienceLevel?: ExperienceLevel;
  collaborationMode?: CollaborationMode;
  city?: string;
  country?: string;
  status?: OpportunityStatus;
  onlyAvailableRoles?: boolean;
  page?: number;
  size?: number;
  sortBy?: "newest" | "deadline" | "title";
}

function appendList(params: URLSearchParams, key: string, values?: string[]) {
  if (!values) return;
  for (const val of values) {
    const cleaned = val.trim();
    if (cleaned) params.append(key, cleaned);
  }
}

export async function searchMusicians(
  input: MusicianSearchParams
): Promise<PagedResponse<MusicianProfile>> {
  const params = new URLSearchParams();
  if (input.q?.trim()) params.set("q", input.q.trim());
  appendList(params, "role", input.roles);
  appendList(params, "genre", input.genres);
  appendList(params, "skill", input.skills);
  if (input.experienceLevel) params.set("experienceLevel", input.experienceLevel);
  if (input.collaborationMode) {
    params.set("collaborationMode", input.collaborationMode);
  }
  if (input.city?.trim()) params.set("city", input.city.trim());
  if (input.country?.trim()) params.set("country", input.country.trim());
  params.set("page", String(Math.max(0, input.page ?? 0)));
  params.set("size", String(input.size ?? 12));
  params.set("sortBy", input.sortBy ?? "newest");

  const { data } = await apiClient.get<PagedResponse<MusicianProfile>>(
    `/api/v1/musicians?${params.toString()}`
  );
  return data;
}

export async function searchOpportunities(
  input: OpportunitySearchParams
): Promise<PagedResponse<Opportunity>> {
  const params = new URLSearchParams();
  if (input.q?.trim()) params.set("q", input.q.trim());
  appendList(params, "role", input.roles);
  if (input.genre?.trim()) params.set("genre", input.genre.trim());
  if (input.experienceLevel) params.set("experienceLevel", input.experienceLevel);
  if (input.collaborationMode) {
    params.set("collaborationMode", input.collaborationMode);
  }
  if (input.city?.trim()) params.set("city", input.city.trim());
  if (input.country?.trim()) params.set("country", input.country.trim());
  params.set("status", input.status ?? "OPEN");
  if (input.onlyAvailableRoles) params.set("onlyAvailableRoles", "true");
  params.set("page", String(Math.max(0, input.page ?? 0)));
  params.set("size", String(input.size ?? 12));
  params.set("sortBy", input.sortBy ?? "newest");

  const { data } = await apiClient.get<PagedResponse<Opportunity>>(
    `/api/v1/opportunities?${params.toString()}`
  );
  return data;
}
