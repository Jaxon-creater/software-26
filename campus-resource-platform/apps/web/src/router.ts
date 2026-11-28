import { createRouter, createWebHistory } from "vue-router";
import { useAuth } from "./stores/auth";
export const router = createRouter({
  history: createWebHistory(),
  routes: [
    { path: "/login", component: () => import("./views/LoginView.vue") },
    { path: "/", component: () => import("./views/DashboardView.vue") },
    { path: "/seats", component: () => import("./views/SeatsView.vue") },
    {
      path: "/reservations",
      component: () => import("./views/ReservationsView.vue"),
    },
    {
      path: "/applications",
      component: () => import("./views/ApplicationsView.vue"),
    },
    { path: "/repairs", component: () => import("./views/RepairsView.vue") },
    {
      path: "/notifications",
      component: () => import("./views/NotificationsView.vue"),
    },
    {
      path: "/admin/resources",
      component: () => import("./views/ResourcesView.vue"),
      meta: { permission: "room:manage" },
    },
    {
      path: "/admin/users",
      component: () => import("./views/UsersView.vue"),
      meta: { permission: "user:manage" },
    },
    {
      path: "/admin/roles",
      component: () => import("./views/RolesView.vue"),
      meta: { permission: "role:manage" },
    },
    {
      path: "/admin/policy",
      component: () => import("./views/PolicyView.vue"),
      meta: { permission: "config:manage" },
    },
    {
      path: "/admin/audit",
      component: () => import("./views/AuditView.vue"),
      meta: { permission: "audit:read" },
    },
    {
      path: "/admin/stats",
      component: () => import("./views/StatsView.vue"),
      meta: { permission: "stats:read" },
    },
    {
      path: "/admin/checkin",
      component: () => import("./views/CheckinView.vue"),
      meta: { permission: "checkin:display" },
    },
    { path: "/:pathMatch(.*)*", redirect: "/" },
  ],
});
router.beforeEach(async (to) => {
  if (to.path === "/login") return true;
  const auth = useAuth();
  try {
    if (!auth.user && !(await auth.load())) return "/login";
  } catch {
    return "/login";
  }
  if (to.meta.permission && !auth.can(String(to.meta.permission))) return "/";
  return true;
});
