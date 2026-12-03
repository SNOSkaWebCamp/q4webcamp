<script setup lang="ts">
import { ref } from "vue";
import { useRouter } from "vue-router";
import { RouterLink } from "vue-router";
import AuthShell from "../components/AuthShell.vue";
import AuthField from "../components/AuthField.vue";
import { login } from "../api/auth";
import { establishSession } from "../api/session";

const phone = ref("");
const router = useRouter();
const password = ref("");
const busy = ref(false);
const errorMessage = ref("");

async function submit(): Promise<void> {
  errorMessage.value = "";
  busy.value = true;
  try {
    const result = await login(phone.value, password.value);
    establishSession(result);
    await router.replace(result.user.role === "ADMIN" ? "/admin/timeline" : "/account");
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
        v-model="phone"
        label="Номер телефона"
        name="phone"
        type="tel"
        autocomplete="tel"
        placeholder="Введите номер телефона"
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
