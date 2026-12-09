import { api } from "./client";
import { ApiError } from "./errors";
import type {
  Branch,
  CareerWeights,
  CareerWeightsRequest,
  CurrentUser,
  Preferences,
  PreferencesRequest,
  Profile,
  ProfileRequest,
  Skill,
  SkillEntry,
  StudentSkill,
} from "./types";

/** Runs a request and maps one expected HTTP status to `null` instead of an error. */
async function orNullOn<T>(status: number, request: () => Promise<T>): Promise<T | null> {
  try {
    return await request();
  } catch (error) {
    if (error instanceof ApiError && error.status === status) return null;
    throw error;
  }
}

// ---------------------------------------------------------------- auth

export const authApi = {
  /** The signed-in user, or `null` when there is no session (not an error). */
  me: () => orNullOn(401, async () => (await api.get<CurrentUser>("/auth/me")).data),
  login: async (body: { email: string; password: string }) =>
    (await api.post<CurrentUser>("/auth/login", body)).data,
  register: async (body: { fullName: string; email: string; password: string }) =>
    (await api.post<CurrentUser>("/auth/register", body)).data,
  logout: async () => {
    await api.post("/auth/logout");
  },
};

// ------------------------------------------------------------- catalog

export const catalogApi = {
  branches: async () => (await api.get<Branch[]>("/branches")).data,
  searchSkills: async (q: string) => (await api.get<Skill[]>("/skills", { params: { q } })).data,
};

// ------------------------------------------------------------- profile

export const profileApi = {
  /** `null` until the student has created a profile (drives onboarding). */
  get: () => orNullOn(404, async () => (await api.get<Profile>("/me/profile")).data),
  put: async (body: ProfileRequest) => (await api.put<Profile>("/me/profile", body)).data,

  skills: async () => (await api.get<StudentSkill[]>("/me/skills")).data,
  putSkills: async (skills: SkillEntry[]) => (await api.put<StudentSkill[]>("/me/skills", { skills })).data,

  preferences: async () => (await api.get<Preferences>("/me/preferences")).data,
  putPreferences: async (body: PreferencesRequest) => (await api.put<Preferences>("/me/preferences", body)).data,

  weights: async () => (await api.get<CareerWeights>("/me/career-weights")).data,
  putWeights: async (body: CareerWeightsRequest) =>
    (await api.put<CareerWeights>("/me/career-weights", body)).data,
};
