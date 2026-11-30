<script setup lang="ts">
import { ref } from "vue";
import { RouterLink } from "vue-router";
import AuthShell from "../components/AuthShell.vue";
import AuthField from "../components/AuthField.vue";
import { confirmPasswordReset, startPasswordReset, verifyPasswordReset } from "../api/auth";

const step = ref<"email" | "code" | "password">("email");
const email = ref("");
const code = ref("");
const password = ref("");
const passwordConfirm = ref("");
const busy = ref(false);
const errorMessage = ref("");
const finished = ref(false);

const title = () => finished.value
  ? "Пароль изменён"
  : step.value === "email" ? "Восстановление пароля" : "Подтверждение почты";

async function submitEmail(): Promise<void> {
  errorMessage.value = "";
  busy.value = true;
  try {
    await startPasswordReset(email.value);
    step.value = "code";
  } catch (error) {
    errorMessage.value = error instanceof Error ? error.message : "Не удалось отправить код.";
  } finally {
    busy.value = false;
  }
}

async function submitCode(): Promise<void> {
  errorMessage.value = "";
  busy.value = true;
  try {
    await verifyPasswordReset(email.value, code.value);
    step.value = "password";
  } catch (error) {
    errorMessage.value = error instanceof Error ? error.message : "Неверно набранный код";
  } finally {
    busy.value = false;
  }
}

async function submitPassword(): Promise<void> {
  errorMessage.value = "";
  if (password.value !== passwordConfirm.value) {
    errorMessage.value = "Неверно набранный пароль";
    return;
  }
  busy.value = true;
  try {
    await confirmPasswordReset({ email: email.value, code: code.value, password: password.value });
    finished.value = true;
    email.value = "";
    code.value = "";
    password.value = "";
    passwordConfirm.value = "";
  } catch (error) {
    errorMessage.value = error instanceof Error ? error.message : "Не удалось изменить пароль.";
  } finally {
    busy.value = false;
  }
}
</script>

<template>
  <AuthShell :title="title()">
    <div v-if="finished" class="recovery-finished">
      <p>Пароль успешно изменён. Теперь войдите с новым паролем.</p>
      <RouterLink class="action-button" to="/login">Войти</RouterLink>
    </div>

    <form v-else-if="step === 'email'" class="auth-form" @submit.prevent="submitEmail">
      <AuthField
        v-model.trim="email"
        label="Почта"
        type="email"
        autocomplete="email"
        placeholder="Введите почту для восстановления пароля"
        required
      />
      <p v-if="errorMessage" class="form-error" role="status">{{ errorMessage }}</p>
      <button class="action-button" type="submit" :disabled="busy">{{ busy ? "Отправляем…" : "Продолжить" }}</button>
      <RouterLink class="text-link" to="/login">Вернуться к авторизации</RouterLink>
    </form>

    <form v-else-if="step === 'code'" class="auth-form" @submit.prevent="submitCode">
      <AuthField
        v-model.trim="code"
        label="Код"
        name="code"
        inputmode="numeric"
        autocomplete="one-time-code"
        maxlength="6"
        placeholder="Введите код, который мы отправили на вашу почту."
        :invalid="Boolean(errorMessage)"
        :error="errorMessage ? 'Неверно набранный код' : undefined"
        required
      />
      <button class="action-button" type="submit" :disabled="busy">{{ busy ? "Проверяем…" : "Подтвердить почту" }}</button>
      <button class="text-link" type="button" @click="step = 'email'; errorMessage = ''">Изменить почту</button>
    </form>

    <form v-else class="auth-form" @submit.prevent="submitPassword">
      <AuthField
        v-model="password"
        label="Новый пароль"
        type="password"
        autocomplete="new-password"
        placeholder="Введите новый пароль"
        minlength="6"
        required
      />
      <AuthField
        v-model="passwordConfirm"
        label="Повторите пароль"
        type="password"
        autocomplete="new-password"
        placeholder="Повторите новый пароль"
        minlength="6"
        :invalid="Boolean(errorMessage)"
        :error="errorMessage || undefined"
        required
      />
      <button class="action-button" type="submit" :disabled="busy">{{ busy ? "Сохраняем…" : "Продолжить" }}</button>
    </form>
  </AuthShell>
</template>
