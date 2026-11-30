<script setup lang="ts">
defineProps<{ title: string; description?: string }>();
</script>

<template>
  <main class="auth-page">
    <section class="auth-card">
      <h1>{{ title }}</h1>
      <p v-if="description" class="auth-description">{{ description }}</p>
      <slot />
    </section>
  </main>
</template>
