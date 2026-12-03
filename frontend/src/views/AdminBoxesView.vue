<script setup lang="ts">
import { computed, onMounted, ref } from "vue";
import AdminShell from "../components/AdminShell.vue";
import { createBox, getBoxes, type BoxRecord, type PetType } from "../api/crm";

const boxes = ref<BoxRecord[]>([]);
const loading = ref(false);
const errorMessage = ref("");
const createFormOpen = ref(false);
const creating = ref(false);
const createError = ref("");
const createSuccess = ref("");
const newBoxName = ref("");
const newBoxType = ref<PetType | "">("");
const newBoxSize = ref<BoxRecord["size"] | "">("");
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

function closeCreateForm(): void {
  createFormOpen.value = false;
  createError.value = "";
  newBoxName.value = "";
  newBoxType.value = "";
  newBoxSize.value = "";
}

function toggleCreateForm(): void {
  if (createFormOpen.value) {
    closeCreateForm();
  } else {
    createSuccess.value = "";
    createError.value = "";
    createFormOpen.value = true;
  }
}

async function saveBox(): Promise<void> {
  const cleanName = newBoxName.value.trim();
  if (!cleanName || !newBoxType.value || !newBoxSize.value || creating.value) return;

  creating.value = true;
  createError.value = "";
  createSuccess.value = "";
  try {
    const created = await createBox({
      name: cleanName,
      boxType: newBoxType.value,
      size: newBoxSize.value,
    });
    boxes.value = [...boxes.value, created];
    createSuccess.value = `Бокс «${created.name}» создан.`;
    closeCreateForm();
  } catch (error) {
    const message = error instanceof Error ? error.message : "Не удалось создать бокс.";
    createError.value = /BOX_ALREADY_EXISTS|уже существует/i.test(message)
      ? "Бокс с таким названием уже существует. Введите другое название."
      : message;
  } finally {
    creating.value = false;
  }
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
        <div class="heading-actions">
          <button type="button" class="create-button" @click="toggleCreateForm">
            {{ createFormOpen ? "Закрыть форму" : "Добавить бокс" }}
          </button>
          <button type="button" class="refresh-button" :disabled="loading" @click="loadBoxes">
            {{ loading ? "Загружаем…" : "Обновить" }}
          </button>
        </div>
      </header>

      <form v-if="createFormOpen" class="box-form" @submit.prevent="saveBox">
        <div class="box-form__heading">
          <div>
            <h2>Новый бокс</h2>
            <p>Укажите название, тип животного и размер.</p>
          </div>
        </div>
        <div class="box-form__fields">
          <label>
            Название
            <input v-model="newBoxName" required maxlength="50" autocomplete="off" placeholder="Например, Кошачий 1">
          </label>
          <label>
            Тип животного
            <select v-model="newBoxType" required>
              <option disabled value="">Выберите тип</option>
              <option value="CAT">Кошка</option>
              <option value="DOG">Собака</option>
            </select>
          </label>
          <label>
            Размер
            <select v-model="newBoxSize" required>
              <option disabled value="">Выберите размер</option>
              <option value="S">Малый · S</option>
              <option value="M">Средний · M</option>
              <option value="L">Большой · L</option>
            </select>
          </label>
        </div>
        <p v-if="createError" class="form-error" role="alert">{{ createError }}</p>
        <div class="box-form__actions">
          <button type="button" class="cancel-button" :disabled="creating" @click="closeCreateForm">Отмена</button>
          <button type="submit" class="submit-button" :disabled="creating || !newBoxName.trim() || !newBoxType || !newBoxSize">
            {{ creating ? "Создаём…" : "Создать бокс" }}
          </button>
        </div>
      </form>

      <p v-if="createSuccess" class="success-state" role="status">{{ createSuccess }}</p>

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
.heading-actions { display: flex; flex-wrap: wrap; justify-content: flex-end; gap: 9px; }
.create-button,.submit-button { padding: 9px 13px; border: 0; border-radius: 7px; color: #fff; background: #202a3a; font: inherit; font-size: 13px; cursor: pointer; }
.refresh-button { padding: 9px 13px; border: 1px solid #dfe4ec; border-radius: 7px; color: #29364a; background: #fff; font: inherit; font-size: 13px; cursor: pointer; }
.refresh-button:disabled { opacity: 0.6; cursor: wait; }
.box-form { display: grid; gap: 14px; margin-bottom: 18px; padding: 18px; border: 1px solid #dfe4ec; border-radius: 10px; background: #f9fafc; }
.box-form__heading h2 { margin: 0; font-size: 16px; }
.box-form__heading p { margin: 5px 0 0; color: #748096; font-size: 12px; }
.box-form__fields { display: grid; grid-template-columns: 1.2fr 1fr 0.8fr; gap: 12px; }
.box-form__fields label { display: grid; gap: 6px; color: #69758b; font-size: 11px; font-weight: 700; }
.box-form__fields input,.box-form__fields select { width: 100%; min-width: 0; height: 40px; padding: 8px 10px; border: 1px solid #dfe4ec; border-radius: 6px; color: #29364a; background: #fff; font: inherit; font-size: 13px; }
.box-form__actions { display: flex; justify-content: flex-end; gap: 9px; }
.cancel-button { padding: 8px 12px; border: 1px solid #dfe4ec; border-radius: 7px; color: #39465b; background: #fff; font: inherit; font-size: 12px; cursor: pointer; }
.cancel-button:disabled,.submit-button:disabled { cursor: not-allowed; opacity: 0.55; }
.form-error { margin: 0; color: #a9322e; font-size: 12px; }
.success-state { margin: 0 0 16px; padding: 11px 13px; border-radius: 8px; color: #16764d; background: #e8f5ee; font-size: 13px; }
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
@media (max-width: 700px) { .box-form__fields { grid-template-columns: 1fr; } }
@media (max-width: 600px) { .boxes-page { width: calc(100% - 28px); padding-top: 28px; } .boxes-heading { align-items: flex-start; flex-direction: column; } h1 { font-size: 23px; } .heading-actions { justify-content: flex-start; width: 100%; } .box-grid { grid-template-columns: 1fr; } }
</style>
