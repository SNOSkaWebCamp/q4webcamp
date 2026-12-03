<script setup lang="ts">
import { computed, onMounted, ref } from "vue";
import AdminShell from "../components/AdminShell.vue";
import { getBoxes, type BoxRecord } from "../api/crm";

const boxes = ref<BoxRecord[]>([]);
const loading = ref(false);
const errorMessage = ref("");
const activeCount = computed(() => boxes.value.filter((box) => box.isActive).length);
const sortedBoxes = computed(() => [...boxes.value].sort((a, b) => a.name.localeCompare(b.name, "ru")));

async function loadBoxes(): Promise<void> {
  loading.value = true;
  errorMessage.value = "";
  try {
    boxes.value = await getBoxes();
  } catch (error) {
    errorMessage.value = error instanceof Error ? error.message : "Не удалось загрузить список боксов.";
  } finally {
    loading.value = false;
  }
}

function typeLabel(type: BoxRecord["boxType"]): string {
  return type === "DOG" ? "Для собак" : "Для кошек";
}

function sizeLabel(size: BoxRecord["size"]): string {
  const labels: Record<BoxRecord["size"], string> = {
    S: "Малый · S",
    M: "Средний · M",
    L: "Большой · L",
  };
  return labels[size];
}

onMounted(() => void loadBoxes());
</script>

<template>
  <AdminShell>
    <main class="boxes-page">
      <header class="boxes-heading">
        <div>
          <p class="eyebrow">Администрирование</p>
          <h1>Боксы</h1>
          <p class="subtitle">Список помещений и их доступность</p>
        </div>
        <button type="button" class="refresh-button" :disabled="loading" @click="loadBoxes">
          {{ loading ? "Загружаем…" : "Обновить" }}
        </button>
      </header>

      <div v-if="!loading && !errorMessage" class="boxes-summary" aria-live="polite">
        <span><strong>{{ boxes.length }}</strong> всего</span>
        <span><strong>{{ activeCount }}</strong> активны</span>
        <span><strong>{{ boxes.length - activeCount }}</strong> неактивны</span>
      </div>

      <p v-if="errorMessage" class="error-state" role="alert">
        {{ errorMessage }}
        <button type="button" @click="loadBoxes">Повторить</button>
      </p>

      <p v-if="loading" class="empty-state">Загружаем боксы…</p>
      <p v-else-if="!errorMessage && boxes.length === 0" class="empty-state">
        Боксов пока нет.
      </p>
      <section v-else-if="!errorMessage" class="box-grid" aria-label="Список боксов">
        <article v-for="box in sortedBoxes" :key="box.id" class="box-card">
          <div class="box-card__top">
            <div class="box-icon" aria-hidden="true">{{ box.boxType === "DOG" ? "П" : "К" }}</div>
            <span :class="['activity-badge', box.isActive ? 'activity-badge--active' : 'activity-badge--inactive']">
              {{ box.isActive ? "Активен" : "Неактивен" }}
            </span>
          </div>
          <h2>{{ box.name }}</h2>
          <dl>
            <div>
              <dt>Тип животного</dt>
              <dd>{{ typeLabel(box.boxType) }}</dd>
            </div>
            <div>
              <dt>Размер</dt>
              <dd>{{ sizeLabel(box.size) }}</dd>
            </div>
          </dl>
          <span class="box-id">Бокс #{{ box.id }}</span>
        </article>
      </section>
    </main>
  </AdminShell>
</template>

<style scoped>
.boxes-page { width: min(1192px, calc(100% - 64px)); margin: 0 auto; padding: 38px 0 48px; color: #202a3a; font-family: Arial, Helvetica, sans-serif; }
.boxes-heading { display: flex; justify-content: space-between; align-items: center; gap: 16px; margin-bottom: 20px; }
.eyebrow { margin: 0 0 6px; color: #748096; font-size: 11px; font-weight: 700; text-transform: uppercase; }
h1 { margin: 0; font-size: 28px; }
.subtitle { margin: 7px 0 0; color: #748096; font-size: 13px; }
.refresh-button { padding: 9px 13px; border: 1px solid #dfe4ec; border-radius: 7px; color: #29364a; background: #fff; font: inherit; font-size: 13px; cursor: pointer; }
.refresh-button:disabled { opacity: 0.6; cursor: wait; }
.boxes-summary { display: flex; flex-wrap: wrap; gap: 20px; margin-bottom: 20px; padding: 13px 15px; border: 1px solid #e1e5eb; border-radius: 8px; color: #748096; background: #f9fafc; font-size: 12px; }
.boxes-summary strong { color: #29364a; font-size: 14px; }
.box-grid { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: 16px; }
.box-card { min-width: 0; padding: 18px; border: 1px solid #dfe4ec; border-radius: 10px; background: #fff; }
.box-card__top { display: flex; justify-content: space-between; align-items: center; gap: 10px; }
.box-icon { display: grid; width: 42px; height: 42px; place-items: center; border-radius: 10px; color: #315fc9; background: #edf3ff; font-size: 16px; font-weight: 700; }
.activity-badge { padding: 5px 8px; border-radius: 6px; font-size: 10px; white-space: nowrap; }
.activity-badge--active { color: #16764d; background: #e8f5ee; }
.activity-badge--inactive { color: #5f6b7d; background: #eef1f5; }
.box-card h2 { overflow-wrap: anywhere; margin: 15px 0 14px; color: #29364a; font-size: 17px; }
.box-card dl { display: grid; gap: 11px; margin: 0; }
.box-card dl div { display: flex; justify-content: space-between; gap: 12px; }
.box-card dt { color: #748096; font-size: 11px; }
.box-card dd { margin: 0; color: #364257; font-size: 12px; text-align: right; }
.box-id { display: block; margin-top: 16px; padding-top: 11px; border-top: 1px solid #edf0f4; color: #8792a4; font-size: 10px; }
.empty-state { padding: 46px 16px; border: 1px solid #dfe4ec; border-radius: 10px; color: #748096; background: #fff; text-align: center; font-size: 13px; }
.error-state { display: flex; justify-content: space-between; gap: 14px; margin: 0; padding: 12px 14px; border-radius: 8px; color: #a9322e; background: #fff0ef; font-size: 13px; }
.error-state button { border: 0; color: inherit; background: transparent; font: inherit; text-decoration: underline; cursor: pointer; }
@media (max-width: 900px) { .box-grid { grid-template-columns: repeat(2, minmax(0, 1fr)); } }
@media (max-width: 600px) { .boxes-page { width: calc(100% - 28px); padding-top: 28px; } h1 { font-size: 23px; } .box-grid { grid-template-columns: 1fr; } }
</style>
