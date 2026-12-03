export interface UserResponse {
  id: number;
  email: string;
  role: "OWNER" | "ADMIN" | string;
  fullName: string;
  phone: string;
  emailVerifiedAt?: string | null;
}

export interface AuthResponse {
  token: string;
  refreshToken: string;
  user: UserResponse;
}

export interface RegisterStartRequest {
  email: string;
  password: string;
  fullName: string;
  phone: string;
}

export interface PasswordResetConfirmRequest {
  email: string;
  code: string;
  password: string;
}

interface ErrorResponse {
  code?: string;
  message?: string;
}

async function request<T>(path: string, init?: RequestInit): Promise<T> {
  let response: Response;
  try {
    response = await fetch(`/api/v1/auth${path}`, {
      ...init,
      headers: {
        Accept: "application/json",
        ...(init?.body ? { "Content-Type": "application/json" } : {}),
        ...init?.headers,
      },
    });
  } catch {
    throw new Error("Не удалось связаться с сервером. Убедитесь, что backend запущен.");
  }

  const data = await response.json().catch(() => ({})) as ErrorResponse & T;
  if (!response.ok) {
    const error = new Error(data.message || "Не удалось выполнить запрос. Попробуйте ещё раз.") as Error & { code?: string; status?: number };
    error.code = data.code;
    error.status = response.status;
    throw error;
  }
  return data;
}

export function login(identifier: string, password: string): Promise<AuthResponse> {
  return request<AuthResponse>("/login", {
    method: "POST",
    body: JSON.stringify({ email: identifier.trim(), password }),
  });
}

export function startRegistration(data: RegisterStartRequest): Promise<{ message: string }> {
  return request<{ message: string }>("/register/start", {
    method: "POST",
    body: JSON.stringify(data),
  });
}

export function confirmRegistration(email: string, code: string): Promise<AuthResponse> {
  return request<AuthResponse>("/register/confirm", {
    method: "POST",
    body: JSON.stringify({ email, code }),
  });
}

export function currentUser(token: string): Promise<UserResponse> {
  return request<UserResponse>("/me", {
    headers: { Authorization: `Bearer ${token}` },
  });
}

export function rotateAuthSession(refreshToken: string): Promise<AuthResponse> {
  return request<AuthResponse>("/refresh", {
    method: "POST",
    body: JSON.stringify({ refreshToken }),
  });
}

export function revokeAuthSession(refreshToken: string): Promise<{ message: string }> {
  return request<{ message: string }>("/logout", {
    method: "POST",
    body: JSON.stringify({ refreshToken }),
  });
}

export function startPasswordReset(email: string): Promise<{ message: string }> {
  return request<{ message: string }>("/password-reset/start", {
    method: "POST",
    body: JSON.stringify({ email: email.trim().toLowerCase() }),
  });
}

export function confirmPasswordReset(data: PasswordResetConfirmRequest): Promise<{ message: string }> {
  return request<{ message: string }>("/password-reset/confirm", {
    method: "POST",
    body: JSON.stringify({ ...data, email: data.email.trim().toLowerCase(), code: data.code.trim() }),
  });
}

export function verifyPasswordReset(email: string, code: string): Promise<{ message: string }> {
  return request<{ message: string }>("/password-reset/verify", {
    method: "POST",
    body: JSON.stringify({ email: email.trim().toLowerCase(), code: code.trim() }),
  });
}
