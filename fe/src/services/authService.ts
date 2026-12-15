import { axiosClient } from "@/api/axiosClient";
import type {
  AuthResponse,
  LoginPayload,
  RegisterPayload,
  ResetPasswordPayload,
  UpdateProfilePayload,
  User,
} from "@/types/api";

/** Auth and profile endpoints. Each function only calls the API and returns `response.data`. */

export async function register(
  payload: RegisterPayload,
): Promise<AuthResponse> {
  const { data } = await axiosClient.post<AuthResponse>(
    "/auth/register",
    payload,
  );
  return data;
}

export async function login(payload: LoginPayload): Promise<AuthResponse> {
  const { data } = await axiosClient.post<AuthResponse>(
    "/auth/login",
    payload,
  );
  return data;
}

/** Asks for a reset link by email. The server answers the same for every address. */
export async function forgotPassword(email: string): Promise<void> {
  await axiosClient.post("/auth/forgot-password", { email });
}

export async function resetPassword(
  payload: ResetPasswordPayload,
): Promise<void> {
  await axiosClient.post("/auth/reset-password", payload);
}

/** Swaps the current (still valid) token for a fresh one. */
export async function refresh(): Promise<AuthResponse> {
  const { data } = await axiosClient.post<AuthResponse>("/auth/refresh");
  return data;
}

export async function fetchMe(): Promise<User> {
  const { data } = await axiosClient.get<User>("/me");
  return data;
}

export async function updateMe(payload: UpdateProfilePayload): Promise<User> {
  const { data } = await axiosClient.patch<User>("/me", payload);
  return data;
}
