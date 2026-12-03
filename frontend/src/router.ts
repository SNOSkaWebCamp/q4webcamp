import { createRouter, createWebHashHistory } from "vue-router";
import LoginView from "./views/LoginView.vue";
import RegisterView from "./views/RegisterView.vue";
import PasswordRecoveryView from "./views/PasswordRecoveryView.vue";
import AccountView from "./views/AccountView.vue";
import AdminDashboardView from "./views/AdminDashboardView.vue";
import AdminTimelineView from "./views/AdminTimelineView.vue";
import AdminBookingsView from "./views/AdminBookingsView.vue";
import AdminBookingDetailView from "./views/AdminBookingDetailView.vue";
import AdminBoxesView from "./views/AdminBoxesView.vue";
import OwnerPetsView from "./views/OwnerPetsView.vue";
import OwnerBookingsView from "./views/OwnerBookingsView.vue";
import OwnerBookingDetailView from "./views/OwnerBookingDetailView.vue";
import OwnerCareReportView from "./views/OwnerCareReportView.vue";
import { authSession } from "./api/session";

export const router = createRouter({
  history: createWebHashHistory(),
  routes: [
    { path: "/", redirect: "/login" },
    { path: "/login", name: "login", component: LoginView },
    { path: "/register", name: "register", component: RegisterView },
    { path: "/forgot-password", name: "forgot-password", component: PasswordRecoveryView },
    { path: "/account", name: "account", component: AccountView, meta: { requiresAuth: true } },
    { path: "/owner/pets", name: "owner-pets", component: OwnerPetsView, meta: { requiresAuth: true, ownerOnly: true } },
    { path: "/owner/bookings", name: "owner-bookings", component: OwnerBookingsView, meta: { requiresAuth: true, ownerOnly: true } },
    { path: "/owner/bookings/:id", name: "owner-booking-detail", component: OwnerBookingDetailView, meta: { requiresAuth: true, ownerOnly: true } },
    { path: "/owner/bookings/:id/report", name: "owner-care-report", component: OwnerCareReportView, meta: { requiresAuth: true, ownerOnly: true } },
    { path: "/admin", redirect: "/admin/timeline" },
    { path: "/admin/dashboard", name: "admin-dashboard", component: AdminDashboardView, meta: { requiresAuth: true, adminOnly: true } },
    { path: "/admin/bookings", name: "admin-bookings", component: AdminBookingsView, meta: { requiresAuth: true, adminOnly: true } },
    { path: "/admin/bookings/:id", name: "admin-booking-detail", component: AdminBookingDetailView, meta: { requiresAuth: true, adminOnly: true } },
    { path: "/admin/boxes", name: "admin-boxes", component: AdminBoxesView, meta: { requiresAuth: true, adminOnly: true } },
    { path: "/admin/timeline", name: "admin-timeline", component: AdminTimelineView, meta: { requiresAuth: true, adminOnly: true } },
    { path: "/:pathMatch(.*)*", redirect: "/login" },
  ],
});

router.beforeEach((to) => {
  const user = authSession.user;
  if (to.meta.requiresAuth && !user) return "/login";
  if (to.meta.adminOnly && user?.role !== "ADMIN") return user ? "/account" : "/login";
  if (to.meta.ownerOnly && user?.role !== "OWNER") return user ? "/admin/timeline" : "/login";
  if (user && ["login", "register", "forgot-password"].includes(String(to.name))) {
    return user.role === "ADMIN" ? "/admin/timeline" : "/account";
  }
  return true;
});
