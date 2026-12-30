"use client";

import { useQueryClient } from "@tanstack/react-query";
import * as React from "react";
import { configureApiAuth } from "@/lib/api-client";
import {
  type AuthCredentials,
  fetchCurrentUser,
  loginUser,
  registerUser,
} from "@/lib/auth-api";
import type { AuthResponse, UserSummary } from "@/lib/types";

const SESSION_STORAGE_KEY = "jambridge-auth-session";

interface StoredSession {
  accessToken: string;
  expiresAt: number; // epoch ms
  user: UserSummary;
}

interface AuthContextValue {
  user: UserSummary | null;
  accessToken: string | null;
  isAuthenticated: boolean;
  isLoading: boolean;
  login: (credentials: AuthCredentials) => Promise<AuthResponse>;
  register: (credentials: AuthCredentials) => Promise<AuthResponse>;
  logout: () => void;
}

const AuthContext = React.createContext<AuthContextValue | null>(null);

function readStoredSession(): StoredSession | null {
  try {
    const raw = window.localStorage.getItem(SESSION_STORAGE_KEY);
    if (!raw) return null;
    const parsed = JSON.parse(raw) as StoredSession;
    if (
      !parsed?.accessToken ||
      !parsed?.user?.id ||
      typeof parsed.expiresAt !== "number"
    ) {
      return null;
    }
    if (Date.now() >= parsed.expiresAt) {
      window.localStorage.removeItem(SESSION_STORAGE_KEY);
      return null;
    }
    return parsed;
  } catch {
    return null;
  }
}

function writeStoredSession(session: StoredSession | null) {
  try {
    if (!session) {
      window.localStorage.removeItem(SESSION_STORAGE_KEY);
    } else {
      window.localStorage.setItem(SESSION_STORAGE_KEY, JSON.stringify(session));
    }
  } catch {
    // Ignore storage quota/privacy mode failures.
  }
}

/**
 * Stateless RS256 Bearer session provider.
 * Note: stores token in localStorage for local MVP convenience; migrating to httpOnly BFF
 * cookies is recommended before public production deployment.
 */
export function AuthProvider({ children }: { children: React.ReactNode }) {
  const queryClient = useQueryClient();
  const [user, setUser] = React.useState<UserSummary | null>(null);
  const [accessToken, setAccessToken] = React.useState<string | null>(null);
  const [isLoading, setIsLoading] = React.useState(true);
  const tokenRef = React.useRef<string | null>(null);

  const clearSession = React.useCallback(() => {
    tokenRef.current = null;
    setAccessToken(null);
    setUser(null);
    writeStoredSession(null);
    queryClient.clear();
  }, [queryClient]);

  const applyAuthResponse = React.useCallback((res: AuthResponse) => {
    const expiresAt = Date.now() + res.expiresIn * 1000;
    tokenRef.current = res.accessToken;
    setAccessToken(res.accessToken);
    setUser(res.user);
    writeStoredSession({
      accessToken: res.accessToken,
      expiresAt,
      user: res.user,
    });
  }, []);

  React.useEffect(() => {
    configureApiAuth({
      getAccessToken: () => tokenRef.current,
      onUnauthorized: () => {
        if (tokenRef.current) {
          clearSession();
        }
      },
    });
  }, [clearSession]);

  // Hydrate and verify any persisted token once on startup.
  React.useEffect(() => {
    let cancelled = false;
    const stored = readStoredSession();
    if (!stored) {
      setIsLoading(false);
      return;
    }

    tokenRef.current = stored.accessToken;
    setAccessToken(stored.accessToken);
    setUser(stored.user);

    fetchCurrentUser()
      .then((freshUser) => {
        if (cancelled) return;
        setUser(freshUser);
        writeStoredSession({
          accessToken: stored.accessToken,
          expiresAt: stored.expiresAt,
          user: freshUser,
        });
      })
      .catch((err: { status?: number }) => {
        if (cancelled) return;
        // Only wipe session on real auth rejection; keep cached user if gateway is briefly offline.
        if (err?.status === 401 || err?.status === 403) {
          clearSession();
        }
      })
      .finally(() => {
        if (!cancelled) setIsLoading(false);
      });

    return () => {
      cancelled = true;
    };
  }, [clearSession]);

  const login = React.useCallback(
    async (credentials: AuthCredentials) => {
      const res = await loginUser(credentials);
      applyAuthResponse(res);
      return res;
    },
    [applyAuthResponse]
  );

  const register = React.useCallback(
    async (credentials: AuthCredentials) => {
      const res = await registerUser(credentials);
      applyAuthResponse(res);
      return res;
    },
    [applyAuthResponse]
  );

  const value = React.useMemo<AuthContextValue>(
    () => ({
      user,
      accessToken,
      isAuthenticated: Boolean(user && accessToken),
      isLoading,
      login,
      register,
      logout: clearSession,
    }),
    [user, accessToken, isLoading, login, register, clearSession]
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth() {
  const ctx = React.useContext(AuthContext);
  if (!ctx) {
    throw new Error("useAuth must be used inside AuthProvider");
  }
  return ctx;
}
