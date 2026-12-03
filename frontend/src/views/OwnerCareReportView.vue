<script setup lang="ts">
import { computed, onMounted, ref, watch } from "vue";
import { useRoute, useRouter } from "vue-router";
import { getBooking, getCareReport, type BookingRecord, type CareReport, type DailyTaskType } from "../api/crm";
import { authSession, endSession } from "../api/session";

const route = useRoute();
const router = useRouter();
const booking = ref<BookingRecord | null>(null);
const report = ref<CareReport | null>(null);
const fromDate = ref("");
const toDate = ref("");
const loadingBooking = ref(false);
const loadingReport = ref(false);
const errorMessage = ref("");
const hasQueried = ref(false);

const groupedTasks = computed(() => {
  const groups = new Map<string, NonNullable<CareReport["tasks"]>>();
  for (const task of report.value?.tasks ?? []) {
    const tasks = groups.get(task.date) ?? [];
    tasks.push(task);
    groups.set(task.date, tasks);
  }
  return [...groups.entries()].sort(([a], [b]) => a.localeCompare(b));
});

function addDays(date: string, days: number): string {
  const value = new Date(`${date}T00:00:00Z`);
  value.setUTCDate(value.getUTCDate() + days);
  return value.toISOString().slice(0, 10);
}

async function loadReport(): Promise<void> {
  if (!booking.value || !fromDate.value || !toDate.value) return;
  if (toDate.value < fromDate.value) {
    errorMessage.value = "Дата окончания должна быть не раньше даты начала.";
    return;
  }
  if (toDate.value > addDays(fromDate.value, 30)) {
    errorMessage.value = "Выберите период не длиннее 31 дня.";
    return;
  }
  loadingReport.value = true;
  errorMessage.value = "";
  hasQueried.value = true;
  try {
    report.value = await getCareReport(booking.value.petId, fromDate.value, toDate.value);
  } catch (error) {
    errorMessage.value = error instanceof Error ? error.message : "Не удалось загрузить дневник ухода.";
    report.value = null;
  } finally {
    loadingReport.value = false;
  }
}

async function loadBooking(): Promise<void> {
  const id = Number(route.params.id);
  if (!Number.isInteger(id) || id < 1) {
    errorMessage.value = "Некорректный номер бронирования.";
    return;
  }
  loadingBooking.value = true;
  errorMessage.value = "";
  try {
    booking.value = await getBooking(id);
    fromDate.value = booking.value.checkInDate;
    toDate.value = booking.value.checkOutDate <= addDays(fromDate.value, 30)
      ? booking.value.checkOutDate
      : addDays(fromDate.value, 30);
    await loadReport();
  } catch (error) {
    errorMessage.value = error instanceof Error ? error.message : "Не удалось загрузить бронирование.";
  } finally {
    loadingBooking.value = false;
  }
}

function logout(): void {
  endSession();
  void router.replace("/login");
}

function formatDate(value: string): string {
  const [year, month, day] = value.split("-").map(Number);
  return new Intl.DateTimeFormat("ru-RU", { day: "numeric", month: "long", year: "numeric" }).format(new Date(year, month - 1, day));
}

function taskTypeLabel(type: DailyTaskType): string {
  const labels: Record<DailyTaskType, string> = {
    FEEDING: "Кормление", DIET: "Питание", WALKING: "Прогулка", HEALTH_CHECK: "Проверка здоровья",
    MEDICATION: "Лекарство", CUSTOM: "Уход",
  };
  return labels[type];
}

function formatCompletedAt(value: string): string {
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) return value;
  return new Intl.DateTimeFormat("ru-RU", { day: "numeric", month: "short", hour: "2-digit", minute: "2-digit" }).format(date);
}

onMounted(() => void loadBooking());
watch(() => route.params.id, () => void loadBooking());
</script>

<template>
  <div class="owner-app">
    <aside class="owner-sidebar">
      <RouterLink to="/owner/bookings" class="brand">ZooCRM</RouterLink>
      <nav class="owner-nav" aria-label="Разделы владельца">
        <RouterLink :to="{ name: 'owner-bookings', query: { new: '1' } }">Новая заявка</RouterLink>
        <RouterLink to="/owner/bookings">Мои заявки</RouterLink>
        <RouterLink :to="{ name: 'owner-care-report', params: { id: route.params.id } }" class="is-active" aria-current="page">Отчёты по питомцам</RouterLink>
      </nav>
      <div class="owner-identity"><span>{{ authSession.user?.fullName || "Владелец" }}</span><button type="button" @click="logout">Выйти</button></div>
    </aside>

    <main class="report-content">
      <div class="report-page">
      <RouterLink class="back-link" :to="{ name: 'owner-booking-detail', params: { id: route.params.id } }">← К бронированию</RouterLink>
      <template v-if="booking">
        <div class="page-heading"><div><p class="eyebrow">{{ report?.petName || "Питомец" }} · заявка #{{ booking.id }}</p><h1>Отчёты по питомцу</h1><p class="subtitle">Отчёт о задачах во время проживания.</p></div></div>
        <form class="range-form" @submit.prevent="loadReport">
          <label>С даты<input v-model="fromDate" type="date" required></label>
          <label>По дату<input v-model="toDate" type="date" required :min="fromDate" :max="fromDate ? addDays(fromDate, 30) : undefined"></label>
          <button type="submit" :disabled="loadingReport || !fromDate || !toDate">{{ loadingReport ? "Загружаем…" : "Показать" }}</button>
          <span class="range-hint">Не более 31 дня за запрос</span>
        </form>
      </template>

      <p v-if="loadingBooking || (loadingReport && !report)" class="state-card">Загружаем дневник ухода…</p>
      <div v-else-if="errorMessage" class="state-card error-state" role="alert"><span>{{ errorMessage }}</span><button v-if="booking" type="button" @click="loadReport">Повторить</button><button v-else type="button" @click="loadBooking">Повторить</button></div>
      <template v-else-if="report">
        <div class="report-summary"><span><strong>{{ report.tasks.length }}</strong> {{ report.tasks.length === 1 ? "событие" : "событий" }}</span><span>{{ formatDate(report.from) }} — {{ formatDate(report.to) }}</span></div>
        <div v-if="!report.tasks.length" class="state-card empty-state"><span class="empty-icon" aria-hidden="true">♡</span><h2>Записей пока нет</h2><p>За выбранный период задач по уходу не найдено.</p></div>
        <section v-else class="day-list" aria-label="События ухода по дням">
          <article v-for="[date, tasks] in groupedTasks" :key="date" class="day-card">
            <h2>{{ formatDate(date) }}</h2>
            <ol class="task-list">
              <li v-for="task in tasks" :key="task.id" class="task-item">
                <time class="task-time">{{ task.scheduledTime || "—" }}</time>
                <div class="task-main"><div class="task-title-row"><div><span class="task-type">{{ taskTypeLabel(task.type) }}</span><h3>{{ task.title }}</h3></div><span :class="['task-status', task.status === 'COMPLETED' ? 'task-status--done' : 'task-status--pending']">{{ task.status === "COMPLETED" ? "Выполнено" : "Ожидает" }}</span></div>
                  <p v-if="task.comment" class="task-comment">{{ task.comment }}</p>
                  <p v-if="task.completedAt" class="completed-at">Отмечено сотрудником · {{ formatCompletedAt(task.completedAt) }}</p>
                </div>
              </li>
            </ol>
          </article>
        </section>
      </template>
      </div>
    </main>
  </div>
</template>

<style scoped>
.owner-app { display: grid; grid-template-columns: 232px minmax(0, 1fr); min-height: 100vh; color: #202a3a; background: #f7f8fb; font-family: Arial, Helvetica, sans-serif; }
.owner-sidebar { position: sticky; top: 0; display: flex; height: 100vh; flex-direction: column; padding: 26px 18px 20px; border-right: 1px solid #e3e7ed; background: #fff; }
.brand { color: #202a3a; font-size: 20px; font-weight: 700; text-decoration: none; }
.owner-nav { display: grid; gap: 6px; margin-top: 40px; }.owner-nav a { display: flex; min-height: 42px; align-items: center; padding: 0 12px; border-radius: 6px; color: #536078; font-size: 13px; text-decoration: none; }.owner-nav a:hover,.owner-nav a.is-active { color: #202a3a; background: #edf2fb; font-weight: 700; }
.owner-identity { display: grid; gap: 8px; margin-top: auto; padding-top: 18px; border-top: 1px solid #edf0f4; color: #485368; font-size: 12px; }.owner-identity button,.error-state button { width: fit-content; border: 0; padding: 3px 0; color: #315fc9; background: transparent; font: inherit; cursor: pointer; }
.report-content { min-width: 0; }.report-page { width: min(1040px, calc(100% - 64px)); margin: 0 auto; padding: 38px 0 56px; }.back-link { color: #315fc9; font-size: 12px; text-decoration: none; }.back-link:hover { text-decoration: underline; }
.page-heading { margin: 24px 0 18px; }.eyebrow { margin: 0 0 7px; color: #748096; font-size: 11px; font-weight: 700; text-transform: uppercase; }h1 { margin: 0; color: #202a3a; font-size: 28px; }.subtitle { margin: 8px 0 0; color: #748096; font-size: 14px; }
.range-form { display: flex; flex-wrap: wrap; align-items: end; gap: 10px; margin-bottom: 16px; padding: 14px; border: 1px solid #e1e5eb; border-radius: 9px; background: #fff; }.range-form label { display: grid; gap: 5px; color: #69758b; font-size: 10px; font-weight: 700; }.range-form input { width: 160px; height: 38px; padding: 0 9px; border: 1px solid #dfe4ec; border-radius: 6px; color: #29364a; background: #fff; font: inherit; font-size: 12px; }.range-form button { height: 38px; padding: 0 12px; border: 0; border-radius: 6px; color: #fff; background: #202a3a; font: inherit; font-size: 12px; cursor: pointer; }.range-form button:disabled { opacity: .55; cursor: wait; }.range-hint { padding-bottom: 10px; color: #8792a4; font-size: 10px; }
.report-summary { display: flex; justify-content: space-between; gap: 14px; margin: 0 0 12px; color: #748096; font-size: 12px; }.report-summary strong { color: #29364a; font-size: 14px; }
.day-list { display: grid; gap: 12px; }.day-card,.state-card { padding: 18px 20px; border: 1px solid #e1e5eb; border-radius: 10px; background: #fff; }.day-card > h2 { margin: 0 0 12px; color: #29364a; font-size: 15px; }
.task-list { display: grid; gap: 0; margin: 0; padding: 0; list-style: none; }.task-item { display: grid; grid-template-columns: 54px 1fr; gap: 12px; padding: 13px 0; border-top: 1px solid #edf0f4; }.task-time { padding-top: 2px; color: #536078; font-size: 12px; font-weight: 700; }.task-title-row { display: flex; justify-content: space-between; align-items: flex-start; gap: 12px; }.task-type { color: #748096; font-size: 10px; }.task-title-row h3 { margin: 4px 0 0; color: #29364a; font-size: 13px; }.task-status { padding: 5px 7px; border-radius: 5px; font-size: 10px; white-space: nowrap; }.task-status--done { color: #16764d; background: #e8f5ee; }.task-status--pending { color: #98650b; background: #fff4d8; }.task-comment { margin: 8px 0 0; color: #536078; font-size: 12px; line-height: 1.5; white-space: pre-wrap; }.completed-at { margin: 7px 0 0; color: #8792a4; font-size: 10px; }
.state-card { padding: 38px 20px; color: #748096; text-align: center; font-size: 13px; }.error-state { display: flex; justify-content: center; align-items: center; gap: 12px; }.error-state button { color: #a9322e; }.empty-state h2 { margin: 12px 0 6px; color: #29364a; font-size: 17px; }.empty-state p { margin: 0; }.empty-icon { display: grid; width: 44px; height: 44px; place-items: center; margin: 0 auto; border-radius: 50%; color: #315fc9; background: #edf3ff; font-size: 21px; }
@media (max-width: 620px) { .owner-app { grid-template-columns: 1fr; }.owner-sidebar { position: static; height: auto; gap: 14px; padding: 14px 16px; border-right: 0; border-bottom: 1px solid #e3e7ed; }.owner-nav { display: flex; flex-wrap: wrap; gap: 4px; margin-top: 0; }.owner-nav a { min-height: 34px; padding: 0 8px; font-size: 11px; }.owner-identity { display: flex; justify-content: space-between; align-items: center; margin-top: 0; padding-top: 10px; }.report-page { width: calc(100% - 28px); padding-top: 24px; } }
@media (max-width: 480px) { h1 { font-size: 24px; }.range-form { align-items: stretch; flex-direction: column; }.range-form input { width: 100%; }.range-hint { padding: 0; }.report-summary { align-items: flex-start; flex-direction: column; }.day-card { padding: 15px; }.task-item { grid-template-columns: 42px 1fr; gap: 8px; }.task-title-row { flex-direction: column; }.task-status { align-self: flex-start; } }
</style>
