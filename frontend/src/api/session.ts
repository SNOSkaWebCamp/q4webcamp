import { reactive } from "vue";
import { currentUser, type AuthResponse, type UserResponse } from "./auth";

const tokenKey = "zoocrm.accessToken";

export function getAccessToken(): string | null {
  return sessionStorage.getItem(tokenKey);
}

export const authSession = reactive({
  user: null as UserResponse | null,
  accountCreated: false,
  restoring: true,
});

export function establishSession(result: AuthResponse, accountCreated = false): void {
  sessionStorage.setItem(tokenKey, result.token);
  authSession.user = result.user;
  authSession.accountCreated = accountCreated;
}

export async function restoreSession(): Promise<void> {
  const token = sessionStorage.getItem(tokenKey);
  if (!token) {
    authSession.restoring = false;
    return;
  }

  try {
    authSession.user = await currentUser(token);
  } catch (error) {
    const status = (error as Error & { status?: number }).status;
    if (status === 401) {
      sessionStorage.removeItem(tokenKey);
    }
  } finally {
    authSession.restoring = false;
  }
}

export function endSession(): void {
  sessionStorage.removeItem(tokenKey);
  authSession.user = null;
  authSession.accountCreated = false;
}
