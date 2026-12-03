<script setup lang="ts">
import { useRouter } from "vue-router";
import AuthShell from "../components/AuthShell.vue";
import { authSession, endSession } from "../api/session";

const router = useRouter();
function logout(): void {
  endSession();
  void router.push("/login");
}
</script>

<template>
  <AuthShell
    :title="`${authSession.accountCreated ? 'Добро пожаловать' : 'Здравствуйте'}, ${authSession.user?.fullName || 'владелец'}`"
    :description="authSession.accountCreated ? 'Почта подтверждена. Ваш аккаунт ZooCRM создан.' : 'Вы вошли в свой аккаунт ZooCRM.'"
  >
    <div class="account-success">
      <div class="success-rule"><span aria-hidden="true">✓</span><span>{{ authSession.accountCreated ? "Аккаунт активен" : "Сессия активна" }}</span></div>
      <dl class="account-details">
        <div><dt>Электронная почта</dt><dd>{{ authSession.user?.email }}</dd></div>
        <div><dt>Роль</dt><dd>{{ authSession.user?.role === "OWNER" ? "Владелец питомца" : authSession.user?.role }}</dd></div>
      </dl>
      <RouterLink v-if="authSession.user?.role === 'OWNER'" class="pets-link" to="/owner/bookings">Перейти к заявкам</RouterLink>
      <button class="secondary-button" type="button" @click="logout">Выйти из аккаунта</button>
    </div>
  </AuthShell>
</template>

<style scoped>
.pets-link { display: block; margin: 0 0 14px; color: #315fc9; font-size: 14px; font-weight: 600; }
</style>
