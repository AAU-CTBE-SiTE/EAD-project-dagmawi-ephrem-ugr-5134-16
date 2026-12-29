export type ExperienceLevel =
  | "BEGINNER"
  | "INTERMEDIATE"
  | "ADVANCED"
  | "PROFESSIONAL";

export type CollaborationMode = "REMOTE" | "ONSITE" | "HYBRID";

export type OpportunityStatus =
  | "DRAFT"
  | "OPEN"
  | "PAUSED"
  | "FILLED"
  | "CLOSED"
  | "EXPIRED";

export type ApplicationStatus =
  | "PENDING"
  | "ACCEPTED"
  | "REJECTED"
  | "WITHDRAWN";

export interface PagedResponse<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  hasNext: boolean;
  hasPrevious: boolean;
}

/** RFC 7807 ProblemDetail returned by all JamBridge Spring Boot services. */
export interface ProblemDetail {
  type?: string;
  title?: string;
  status?: number;
  detail?: string;
  instance?: string;
  errors?: Record<string, string>;
}

export interface UserSummary {
  id: string;
  email: string;
  roles: string[];
}

export interface AuthResponse {
  accessToken: string;
  tokenType: string;
  expiresInSeconds: number;
  user: UserSummary;
}

export interface MusicianProfile {
  id: string;
  userId: string;
  displayName: string;
  bio: string | null;
  experienceLevel: ExperienceLevel;
  collaborationMode: CollaborationMode;
  city: string | null;
  country: string | null;
  discoverable: boolean;
  musicalRoles: string[];
  genres: string[];
  skills: string[];
  createdAt: string;
  updatedAt: string;
}

export interface RoleRequirement {
  id: string;
  musicalRole: string;
  openPositions: number;
  filledPositions: number;
  remainingPositions: number;
}

export interface Opportunity {
  id: string;
  creatorId: string;
  title: string;
  description: string;
  genre: string | null;
  experienceLevel: ExperienceLevel;
  collaborationMode: CollaborationMode;
  city: string | null;
  country: string | null;
  status: OpportunityStatus;
  expired: boolean;
  deadline: string | null;
  totalOpenPositions: number;
  totalFilledPositions: number;
  remainingPositions: number;
  roleRequirements: RoleRequirement[];
  createdAt: string;
  updatedAt: string;
}
