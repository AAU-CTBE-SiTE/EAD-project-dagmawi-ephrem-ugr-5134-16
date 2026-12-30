import { apiClient } from "./api-client";
import type { AuthResponse, UserSummary } from "./types";

export interface AuthCredentials {
  email: string;
  password: string;
}

export async function registerUser(
  credentials: AuthCredentials
): Promise<AuthResponse> {
  const { data } = await apiClient.post<AuthResponse>(
    "/api/v1/auth/register",
    credentials
  );
  return data;
}

export async function loginUser(
  credentials: AuthCredentials
): Promise<AuthResponse> {
  const { data } = await apiClient.post<AuthResponse>(
    "/api/v1/auth/login",
    credentials
  );
  return data;
}

export async function fetchCurrentUser(): Promise<UserSummary> {
  const { data } = await apiClient.get<UserSummary>("/api/v1/auth/me");
  return data;
}
