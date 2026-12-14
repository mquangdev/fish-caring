import { axiosClient } from "@/api/axiosClient";
import type {
  AuthResponse,
  GoogleLoginPayload,
  LoginPayload,
  RegisterPayload,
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

export async function loginWithGoogle(
  payload: GoogleLoginPayload,
): Promise<AuthResponse> {
  const { data } = await axiosClient.post<AuthResponse>("/auth/google", payload);
  return data;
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
