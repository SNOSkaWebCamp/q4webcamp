<script setup lang="ts">
import { onMounted } from "vue";
import { useRoute, useRouter } from "vue-router";
import { authSession, restoreSession } from "./api/session";

const route = useRoute();
const router = useRouter();

onMounted(async () => {
  await restoreSession();
  if (authSession.user && !route.meta.requiresAuth) {
    await router.replace(authSession.user.role === "ADMIN" ? "/admin/timeline" : "/account");
  }
});

</script>

<template>
  <main v-if="authSession.restoring" class="loading-screen" aria-live="polite">
    <span aria-hidden="true">🐾</span>
    <span>Проверяем сессию…</span>
  </main>
  <RouterView v-else />
</template>
