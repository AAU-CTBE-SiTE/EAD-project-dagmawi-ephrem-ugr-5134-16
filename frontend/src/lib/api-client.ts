import axios, { AxiosError, type AxiosInstance } from "axios";
import { env } from "./env";
import type { ProblemDetail } from "./types";

/**
 * Normalized client error wrapping JamBridge's RFC 7807 ProblemDetail responses.
 */
export class ApiError extends Error {
  readonly status: number;
  readonly type: string;
  readonly title: string;
  readonly fieldErrors: Record<string, string>;

  constructor(params: {
    status: number;
    type: string;
    title: string;
    detail: string;
    fieldErrors?: Record<string, string>;
  }) {
    super(params.detail);
    this.name = "ApiError";
    this.status = params.status;
    this.type = params.type;
    this.title = params.title;
    this.fieldErrors = params.fieldErrors ?? {};
  }
}

type TokenGetter = () => string | null;
type UnauthorizedHandler = () => void;

let tokenGetter: TokenGetter = () => null;
let unauthorizedHandler: UnauthorizedHandler | null = null;

/**
 * Registered by the auth provider (JAM-29) so the Axios client stays decoupled from React context.
 */
export function configureApiAuth(options: {
  getAccessToken: TokenGetter;
  onUnauthorized?: UnauthorizedHandler;
}) {
  tokenGetter = options.getAccessToken;
  unauthorizedHandler = options.onUnauthorized ?? null;
}

export function normalizeApiError(error: unknown): ApiError {
  if (error instanceof ApiError) {
    return error;
  }
  if (axios.isAxiosError(error)) {
    const axiosError = error as AxiosError<ProblemDetail>;
    const status = axiosError.response?.status ?? 0;
    const data = axiosError.response?.data;

    if (data && typeof data === "object") {
      return new ApiError({
        status,
        type: data.type ?? "urn:jambridge:error:http",
        title: data.title ?? "Request Failed",
        detail: data.detail ?? axiosError.message ?? "Unable to complete request.",
        fieldErrors: data.errors,
      });
    }
    if (!axiosError.response) {
      return new ApiError({
        status: 0,
        type: "urn:jambridge:error:network",
        title: "Network Error",
        detail:
          "Cannot reach the JamBridge API gateway. Check that services are running.",
      });
    }
    return new ApiError({
      status,
      type: "urn:jambridge:error:http",
      title: `HTTP ${status}`,
      detail: axiosError.message || "Unexpected server response.",
    });
  }
  return new ApiError({
    status: 0,
    type: "urn:jambridge:error:unknown",
    title: "Unexpected Error",
    detail: error instanceof Error ? error.message : "Something went wrong.",
  });
}

export const apiClient: AxiosInstance = axios.create({
  baseURL: env.apiBaseUrl,
  timeout: 20_000,
  headers: {
    "Content-Type": "application/json",
    Accept: "application/json, application/problem+json",
  },
});

apiClient.interceptors.request.use((config) => {
  const token = tokenGetter();
  if (token && !config.headers.Authorization) {
    config.headers.Authorization = `Bearer ${token}`;
  }
  return config;
});

apiClient.interceptors.response.use(
  (response) => response,
  (error) => {
    const normalized = normalizeApiError(error);
    if (normalized.status === 401 && unauthorizedHandler) {
      unauthorizedHandler();
    }
    return Promise.reject(normalized);
  }
);
