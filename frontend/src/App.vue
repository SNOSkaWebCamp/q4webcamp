<script setup lang="ts">
import { onMounted } from "vue";
import AccountView from "./views/AccountView.vue";
import { authSession, restoreSession } from "./api/session";

onMounted(restoreSession);
</script>

<template>
  <main v-if="authSession.restoring" class="loading-screen" aria-live="polite">
    <span aria-hidden="true">🐾</span>
    <span>Проверяем сессию…</span>
  </main>
  <AccountView v-else-if="authSession.user" />
  <RouterView v-else />
</template>
