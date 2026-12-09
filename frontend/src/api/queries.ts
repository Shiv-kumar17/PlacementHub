import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { ensureCsrfToken } from "./client";
import { authApi, catalogApi, profileApi } from "./endpoints";
import type { CareerWeightsRequest, PreferencesRequest, ProfileRequest, SkillEntry } from "./types";

/** Every cache key in one place, so invalidation can't drift from the queries. */
export const queryKeys = {
  me: ["me"] as const,
  profile: ["me", "profile"] as const,
  skills: ["me", "skills"] as const,
  preferences: ["me", "preferences"] as const,
  weights: ["me", "career-weights"] as const,
  branches: ["catalog", "branches"] as const,
  skillSearch: (q: string) => ["catalog", "skills", q] as const,
};

// ---------------------------------------------------------------- auth

export function useCurrentUser() {
  return useQuery({ queryKey: queryKeys.me, queryFn: authApi.me, staleTime: 5 * 60_000 });
}

export function useLogin() {
  const client = useQueryClient();
  return useMutation({
    mutationFn: authApi.login,
    onSuccess: async (user) => {
      await ensureCsrfToken(true); // login rotates the CSRF token
      client.setQueryData(queryKeys.me, user);
    },
  });
}

export function useRegister() {
  const client = useQueryClient();
  return useMutation({
    mutationFn: authApi.register,
    onSuccess: async (user) => {
      await ensureCsrfToken(true);
      client.setQueryData(queryKeys.me, user);
    },
  });
}

export function useLogout() {
  const client = useQueryClient();
  return useMutation({
    mutationFn: authApi.logout,
    onSettled: async () => {
      // Drop every cached response so nothing of this user survives in memory.
      client.clear();
      client.setQueryData(queryKeys.me, null);
      await ensureCsrfToken(true).catch(() => undefined);
    },
  });
}

// ------------------------------------------------------------- catalog

export function useBranches() {
  return useQuery({ queryKey: queryKeys.branches, queryFn: catalogApi.branches, staleTime: Infinity });
}

export function useSkillSearch(q: string) {
  const query = q.trim();
  return useQuery({
    queryKey: queryKeys.skillSearch(query.toLowerCase()),
    queryFn: () => catalogApi.searchSkills(query),
    enabled: query.length > 0,
    staleTime: 10 * 60_000,
  });
}

// ------------------------------------------------------------- profile

export function useProfile() {
  return useQuery({ queryKey: queryKeys.profile, queryFn: profileApi.get });
}

export function useSaveProfile() {
  const client = useQueryClient();
  return useMutation({
    mutationFn: (body: ProfileRequest) => profileApi.put(body),
    onSuccess: (profile) => client.setQueryData(queryKeys.profile, profile),
  });
}

export function useStudentSkills() {
  return useQuery({ queryKey: queryKeys.skills, queryFn: profileApi.skills });
}

export function useSaveSkills() {
  const client = useQueryClient();
  return useMutation({
    mutationFn: (skills: SkillEntry[]) => profileApi.putSkills(skills),
    onSuccess: (skills) => client.setQueryData(queryKeys.skills, skills),
  });
}

export function usePreferences() {
  return useQuery({ queryKey: queryKeys.preferences, queryFn: profileApi.preferences });
}

export function useSavePreferences() {
  const client = useQueryClient();
  return useMutation({
    mutationFn: (body: PreferencesRequest) => profileApi.putPreferences(body),
    onSuccess: (preferences) => client.setQueryData(queryKeys.preferences, preferences),
  });
}

export function useCareerWeights() {
  return useQuery({ queryKey: queryKeys.weights, queryFn: profileApi.weights });
}

export function useSaveCareerWeights() {
  const client = useQueryClient();
  return useMutation({
    mutationFn: (body: CareerWeightsRequest) => profileApi.putWeights(body),
    onSuccess: (weights) => client.setQueryData(queryKeys.weights, weights),
  });
}
