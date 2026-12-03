<script setup lang="ts">
import { ref } from "vue";
import { useRouter } from "vue-router";
import { RouterLink } from "vue-router";
import AuthShell from "../components/AuthShell.vue";
import AuthField from "../components/AuthField.vue";
import { login } from "../api/auth";
import { establishSession } from "../api/session";
import { homeRouteForRole } from "../navigation";

const identifier = ref("");
const router = useRouter();
const password = ref("");
const busy = ref(false);
const errorMessage = ref("");

async function submit(): Promise<void> {
  errorMessage.value = "";
  busy.value = true;
  try {
    const result = await login(identifier.value, password.value);
    establishSession(result);
    await router.replace(homeRouteForRole(result.user.role));
  } catch {
    errorMessage.value = "Неверный номер телефона или пароль";
  } finally {
    busy.value = false;
  }
}
</script>

<template>
  <AuthShell title="Авторизация">
    <form class="auth-form login-form" @submit.prevent="submit">
      <AuthField
        v-model="identifier"
        label="Телефон или почта"
        name="identifier"
        type="text"
        autocomplete="username"
        placeholder="Введите телефон или почту"
        :invalid="Boolean(errorMessage)"
        required
      />
      <AuthField
        v-model="password"
        label="Пароль"
        name="password"
        type="password"
        autocomplete="current-password"
        placeholder="Введите пароль"
        :invalid="Boolean(errorMessage)"
        required
      />
      <p v-if="errorMessage" class="form-error" role="alert">{{ errorMessage }}</p>
      <button class="action-button" type="submit" :disabled="busy">{{ busy ? "Входим…" : "Войти" }}</button>
      <RouterLink class="action-button action-secondary" to="/register">Зарегистрироваться</RouterLink>
      <RouterLink class="forgot-link" to="/forgot-password">Забыли пароль?</RouterLink>
    </form>
  </AuthShell>
</template>
