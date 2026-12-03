import { reactive } from "vue";
import {
  currentUser,
  revokeAuthSession,
  rotateAuthSession,
  type AuthResponse,
  type UserResponse,
} from "./auth";

const accessTokenKey = "zoocrm.accessToken";
const refreshTokenKey = "zoocrm.refreshToken";
let refreshInFlight: Promise<string | null> | null = null;
let sessionRevision = 0;

export function getAccessToken(): string | null {
  return sessionStorage.getItem(accessTokenKey);
}

function getRefreshToken(): string | null {
  return sessionStorage.getItem(refreshTokenKey);
}

export const authSession = reactive({
  user: null as UserResponse | null,
  restoring: true,
});

export function establishSession(result: AuthResponse): void {
  sessionRevision += 1;
  sessionStorage.setItem(accessTokenKey, result.token);
  sessionStorage.setItem(refreshTokenKey, result.refreshToken);
  authSession.user = result.user;
}

function clearLocalSession(): void {
  sessionRevision += 1;
  sessionStorage.removeItem(accessTokenKey);
  sessionStorage.removeItem(refreshTokenKey);
  authSession.user = null;
}

function expireSession(): void {
  clearLocalSession();
  window.dispatchEvent(new Event("zoocrm:session-expired"));
}

async function performRefresh(): Promise<string | null> {
  const refreshToken = getRefreshToken();
  if (!refreshToken) return null;
  const startingRevision = sessionRevision;

  try {
    const result = await rotateAuthSession(refreshToken);
    if (!result.token || !result.refreshToken || !result.user) return null;
    if (sessionRevision !== startingRevision || getRefreshToken() !== refreshToken) {
      void revokeAuthSession(result.refreshToken).catch(() => undefined);
      return null;
    }
    establishSession(result);
    return result.token;
  } catch (error) {
    const status = (error as Error & { status?: number }).status;
    if (
      (status === 401 || status === 403)
      && sessionRevision === startingRevision
      && getRefreshToken() === refreshToken
    ) expireSession();
    return null;
  }
}

export function refreshAccessToken(): Promise<string | null> {
  if (!refreshInFlight) {
    refreshInFlight = performRefresh().finally(() => {
      refreshInFlight = null;
    });
  }
  return refreshInFlight;
}

function withBearerToken(init: RequestInit | undefined, token: string | null): RequestInit {
  const headers = new Headers(init?.headers);
  if (token) headers.set("Authorization", `Bearer ${token}`);
  else headers.delete("Authorization");
  return { ...init, headers };
}

export async function authenticatedFetch(input: RequestInfo | URL, init?: RequestInit): Promise<Response> {
  const currentToken = getAccessToken();
  const response = await fetch(input, withBearerToken(init, currentToken));
  if (response.status !== 401 || !currentToken) return response;
  if (getAccessToken() !== currentToken) return response;
  if (!getRefreshToken()) {
    expireSession();
    return response;
  }

  const refreshedToken = await refreshAccessToken();
  if (!refreshedToken || getAccessToken() !== refreshedToken) return response;

  const retryResponse = await fetch(input, withBearerToken(init, refreshedToken));
  if (retryResponse.status === 401 && getAccessToken() === refreshedToken) expireSession();
  return retryResponse;
}

export async function restoreSession(): Promise<void> {
  const token = getAccessToken();
  if (!token && !getRefreshToken()) {
    authSession.restoring = false;
    return;
  }

  try {
    if (!token) {
      await refreshAccessToken();
    } else {
      try {
        authSession.user = await currentUser(token);
      } catch (error) {
        const status = (error as Error & { status?: number }).status;
        if (status === 401) await refreshAccessToken();
      }
    }
  } finally {
    authSession.restoring = false;
  }
}

export function endSession(): void {
  const refreshToken = getRefreshToken();
  clearLocalSession();
  if (refreshToken) void revokeAuthSession(refreshToken).catch(() => undefined);
}
