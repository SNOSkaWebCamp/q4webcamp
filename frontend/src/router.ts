import { createRouter, createWebHashHistory } from "vue-router";
import LoginView from "./views/LoginView.vue";
import RegisterView from "./views/RegisterView.vue";
import PasswordRecoveryView from "./views/PasswordRecoveryView.vue";

export const router = createRouter({
  history: createWebHashHistory(),
  routes: [
    { path: "/", redirect: "/login" },
    { path: "/login", name: "login", component: LoginView },
    { path: "/register", name: "register", component: RegisterView },
    { path: "/forgot-password", name: "forgot-password", component: PasswordRecoveryView },
    { path: "/:pathMatch(.*)*", redirect: "/login" },
  ],
});
