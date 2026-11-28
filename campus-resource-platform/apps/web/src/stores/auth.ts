import { defineStore } from "pinia";
import { ref } from "vue";
import { api } from "../api";
import type { Identity } from "../types";
export const useAuth = defineStore("auth", () => {
  const user = ref<Identity | null>(null);
  const can = (p: string) =>
    !!user.value &&
    (user.value.permissions.includes(p) ||
      user.value.permissions.includes("*"));
  async function load() {
    if (!sessionStorage.getItem("campus-token")) return false;
    user.value = await api.get<Identity>("/api/auth/me");
    return true;
  }
  async function login(username: string, password: string) {
    const result = await api.post<{ token: string; user: Identity }>(
      "/api/auth/login",
      { username, password },
    );
    sessionStorage.setItem("campus-token", result.token);
    user.value = result.user;
  }
  async function logout() {
    try {
      await api.post("/api/auth/logout");
    } finally {
      sessionStorage.removeItem("campus-token");
      user.value = null;
    }
  }
  return { user, can, load, login, logout };
});
