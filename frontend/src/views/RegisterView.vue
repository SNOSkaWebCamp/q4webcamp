<script setup lang="ts">
import { nextTick, ref } from "vue";
import { useRouter } from "vue-router";
import AuthShell from "../components/AuthShell.vue";
import AuthField from "../components/AuthField.vue";
import { confirmRegistration, startRegistration, type RegisterStartRequest } from "../api/auth";
import { establishSession } from "../api/session";
import { homeRouteForRole } from "../navigation";

const step = ref<"details" | "code">("details");
const router = useRouter();
const fullName = ref("");
const phone = ref("");
const email = ref("");
const password = ref("");
const passwordConfirm = ref("");
const code = ref("");
const busy = ref(false);
const resending = ref(false);
const errorMessage = ref("");
const successMessage = ref("");
const passwordMismatch = ref(false);
const registration = ref<RegisterStartRequest | null>(null);

function asMessage(error: unknown): string {
  return error instanceof Error ? error.message : "Не удалось выполнить запрос. Попробуйте ещё раз.";
}

async function submitDetails(): Promise<void> {
  errorMessage.value = "";
  successMessage.value = "";
  passwordMismatch.value = false;
  if (password.value !== passwordConfirm.value) {
    passwordMismatch.value = true;
    return;
  }

  const payload: RegisterStartRequest = {
    fullName: fullName.value.trim(),
    phone: phone.value.trim(),
    email: email.value.trim().toLowerCase(),
    password: password.value,
  };
  registration.value = payload;
  busy.value = true;
  try {
    await startRegistration(payload);
    step.value = "code";
    await nextTick();
    document.querySelector<HTMLInputElement>("input[name=code]")?.focus();
  } catch (error) {
    errorMessage.value = asMessage(error);
  } finally {
    busy.value = false;
  }
}

async function submitCode(): Promise<void> {
  errorMessage.value = "";
  successMessage.value = "";
  if (!/^\d{6}$/.test(code.value.trim())) {
    errorMessage.value = "Введите шестизначный код из письма.";
    return;
  }
  if (!registration.value) {
    step.value = "details";
    errorMessage.value = "Заполните форму регистрации и запросите код ещё раз.";
    return;
  }

  busy.value = true;
  try {
    const result = await confirmRegistration(registration.value.email, code.value.trim());
    establishSession(result);
    await router.replace(homeRouteForRole(result.user.role));
    registration.value = null;
    password.value = "";
    passwordConfirm.value = "";
  } catch (error) {
    errorMessage.value = asMessage(error);
  } finally {
    busy.value = false;
  }
}

async function resendCode(): Promise<void> {
  errorMessage.value = "";
  successMessage.value = "";
  if (!registration.value) {
    step.value = "details";
    errorMessage.value = "Заполните форму регистрации и запросите новый код.";
    return;
  }

  resending.value = true;
  try {
    await startRegistration(registration.value);
    successMessage.value = "Новый код отправлен на почту.";
  } catch (error) {
    errorMessage.value = asMessage(error);
  } finally {
    resending.value = false;
  }
}

function editDetails(): void {
  errorMessage.value = "";
  successMessage.value = "";
  step.value = "details";
}
</script>

<template>
  <AuthShell
    :title="step === 'details' ? 'Регистрация' : 'Подтверждение почты'"
  >
    <form v-if="step === 'details'" class="form" @submit.prevent="submitDetails">
      <AuthField
        v-model="fullName"
        label="Имя и фамилия"
        name="fullName"
        autocomplete="name"
        placeholder="Введите имя и фамилию"
        maxlength="100"
        required
      />
      <AuthField
        v-model="phone"
        label="Номер телефона"
        name="phone"
        type="tel"
        autocomplete="tel"
        placeholder="Введите номер телефона"
        maxlength="20"
        required
      />
      <AuthField
        v-model="email"
        label="Почта"
        name="email"
        type="email"
        autocomplete="email"
        placeholder="Введите почту"
        maxlength="255"
        required
      />
      <AuthField
        v-model="password"
        label="Придумайте пароль"
        name="password"
        type="password"
        autocomplete="new-password"
        placeholder="Введите пароль"
        minlength="6"
        required
      />
      <AuthField
        v-model="passwordConfirm"
        label="Повторите пароль"
        name="passwordConfirm"
        type="password"
        autocomplete="new-password"
        placeholder="Повторите пароль"
        minlength="6"
        :invalid="passwordMismatch"
        :error="passwordMismatch ? 'Неверно набранный пароль' : undefined"
        required
      />
      <div v-if="errorMessage" class="form-error" role="alert">{{ errorMessage }}</div>
      <button class="action-button" type="submit" :disabled="busy">
        {{ busy ? "Отправляем…" : "Продолжить" }}
      </button>
    </form>

    <section v-else class="code-step">
      <form class="form" @submit.prevent="submitCode">
        <p v-if="successMessage" class="success-message" role="status">{{ successMessage }}</p>
        <AuthField
          v-model="code"
          label="Код"
          name="code"
          inputmode="numeric"
          autocomplete="one-time-code"
          pattern="[0-9]{6}"
          maxlength="6"
          placeholder="Введите код, который мы отправили на вашу почту."
          :invalid="Boolean(errorMessage)"
          :error="errorMessage ? 'Неверно набранный код' : undefined"
          required
        />
        <button class="action-button" type="submit" :disabled="busy">
          {{ busy ? "Проверяем…" : "Подтвердить почту" }}
        </button>
        <button class="text-link" type="button" :disabled="resending" @click="resendCode">{{ resending ? "Отправляем…" : "Отправить код ещё раз" }}</button>
        <button class="text-link" type="button" @click="editDetails">Вернуться к регистрации</button>
      </form>
    </section>
  </AuthShell>
</template>



