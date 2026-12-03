<script setup lang="ts">
import { computed, ref, watch } from "vue";
import AdminShell from "../components/AdminShell.vue";
import {
  getDashboard,
  getTasks,
  createTask,
  updateTask,
  deleteTask,
  toggleTask,
  type DailyTask,
  type DailyTaskType,
  type DailyTaskInput,
  type DashboardGuest,
  type DashboardResponse,
} from "../api/crm";

type GuestFilter = "all" | "arrivals" | "departures" | "care";

function todayString(): string {
  const date = new Date();
  const year = date.getFullYear();
  const month = String(date.getMonth() + 1).padStart(2, "0");
  const day = String(date.getDate()).padStart(2, "0");
  return `${year}-${month}-${day}`;
}

const selectedDate = ref(todayString());
const selectedFilter = ref<GuestFilter>("all");
const selectedBookingId = ref<number | null>(null);
const dashboard = ref<DashboardResponse | null>(null);
const tasks = ref<DailyTask[]>([]);
const loading = ref(false);
const tasksLoading = ref(false);
const togglingTaskId = ref<number | null>(null);
const errorMessage = ref("");
const taskErrorMessage = ref("");
const taskFormError = ref("");
const taskSaving = ref(false);
const taskFormOpen = ref(false);
const editingTaskId = ref<number | null>(null);
const taskTitle = ref("");
const taskType = ref<DailyTaskType>("CUSTOM");
const taskDate = ref(selectedDate.value);
const taskTime = ref("");
const taskComment = ref("");

const guests = computed(() => dashboard.value?.guests ?? []);
const careGuests = computed(() => guests.value.filter(hasCareInstructions));
const visibleGuests = computed(() => {
  if (selectedFilter.value === "arrivals") {
    return guests.value.filter((guest) => guest.checkInDate === selectedDate.value);
  }
  if (selectedFilter.value === "departures") {
    return guests.value.filter((guest) => guest.checkOutDate === selectedDate.value);
  }
  if (selectedFilter.value === "care") {
    return careGuests.value;
  }
  return guests.value;
});

const selectedGuest = computed(() =>
  visibleGuests.value.find((guest) => guest.bookingId === selectedBookingId.value) ?? visibleGuests.value[0] ?? null,
);
const guestTasks = computed(() =>
  tasks.value.filter((task) => task.bookingId === selectedGuest.value?.bookingId),
);
const completedGuestTasks = computed(() => guestTasks.value.filter((task) => task.status === "COMPLETED").length);
const guestTaskSummary = computed(() => guestTasks.value.length > 0 && completedGuestTasks.value === guestTasks.value.length
  ? "Все задачи выполнены"
  : guestTasks.value.length > 0
    ? `${completedGuestTasks.value} из ${guestTasks.value.length} выполнено`
    : "Нет задач на этот день");
const canManageTasks = computed(() => selectedGuest.value?.bookingStatus === "CHECKED_IN");
const lastTaskDate = computed(() => {
  const checkOutDate = selectedGuest.value?.checkOutDate;
  if (!checkOutDate) return "";
  const [year, month, day] = checkOutDate.split("-").map(Number);
  const date = new Date(year, month - 1, day - 1);
  return `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, "0")}-${String(date.getDate()).padStart(2, "0")}`;
});

function hasCareInstructions(guest: DashboardGuest): boolean {
  return Boolean(guest.careInstructions?.trim() || guest.dietRestrictions?.trim());
}

function petTypeLabel(type: DashboardGuest["petType"]): string {
  return type === "DOG" ? "Собака" : "Кот";
}

function statusBadges(guest: DashboardGuest): Array<{ label: string; className: string }> {
  if (guest.checkOutDate === selectedDate.value) return [{ label: "Выезжает", className: "status--departure" }];
  const badges: Array<{ label: string; className: string }> = [];
  const needsCare = hasCareInstructions(guest);
  if (needsCare) badges.push({ label: "На лечении", className: "status--care" });
  if (guest.checkInDate === selectedDate.value || (!needsCare && guest.bookingStatus === "CHECKED_IN")) {
    badges.push({ label: "Заехал", className: "status--arrival" });
  } else if (!badges.length && guest.bookingStatus === "CONFIRMED") {
    badges.push({ label: "Подтверждена", className: "status--confirmed" });
  }
  return badges;
}

function guestAccentClass(guest: DashboardGuest): string {
  if (guest.checkOutDate === selectedDate.value) return "guest-card--departure";
  if (guest.checkInDate === selectedDate.value) return "guest-card--arrival";
  if (hasCareInstructions(guest)) return "guest-card--care";
  return "guest-card--arrival";
}

function formatDate(value: string): string {
  const [year, month, day] = value.split("-").map(Number);
  return new Intl.DateTimeFormat("ru-RU", {
    day: "2-digit",
    month: "long",
    year: "numeric",
  }).format(new Date(year, month - 1, day, 12));
}

function formatLongSelectedDate(value: string): string {
  return formatDate(value).replace(" г.", "");
}

function formatCompactDateRange(startValue: string, endValue: string): string {
  const [startYear, startMonth, startDay] = startValue.split("-").map(Number);
  const [endYear, endMonth, endDay] = endValue.split("-").map(Number);
  const start = new Date(startYear, startMonth - 1, startDay, 12);
  const end = new Date(endYear, endMonth - 1, endDay, 12);
  const day = (date: Date) => new Intl.DateTimeFormat("ru-RU", { day: "2-digit" }).format(date);
  const month = (date: Date) => new Intl.DateTimeFormat("ru-RU", { month: "short" }).format(date).replace(".", "");
  if (startYear === endYear && startMonth === endMonth) return `${day(start)} — ${day(end)} ${month(end)}. ${endYear}`;
  if (startYear === endYear) return `${day(start)} ${month(start)}. — ${day(end)} ${month(end)}. ${endYear}`;
  return `${formatDate(startValue)} — ${formatDate(endValue)}`;
}

function formatDetailDateRange(startValue: string, endValue: string): string {
  const start = formatDate(startValue);
  const end = formatDate(endValue);
  const startYear = Number(startValue.slice(0, 4));
  const endYear = Number(endValue.slice(0, 4));
  return startYear === endYear ? `${start.replace(` ${startYear} г.`, "")} — ${end}` : `${start} — ${end}`;
}

function formatPhone(value: string): string {
  const digits = value.replace(/\D/g, "");
  const normalized = digits.length === 11 && digits.startsWith("8") ? `7${digits.slice(1)}` : digits;
  if (normalized.length !== 11 || !normalized.startsWith("7")) return value;
  return `+7 (${normalized.slice(1, 4)}) ${normalized.slice(4, 7)}-${normalized.slice(7, 9)}-${normalized.slice(9)}`;
}

async function loadDashboard(): Promise<void> {
  loading.value = true;
  tasksLoading.value = true;
  errorMessage.value = "";
  taskErrorMessage.value = "";

  const [dashboardResult, taskResult] = await Promise.allSettled([
    getDashboard(selectedDate.value),
    getTasks(selectedDate.value),
  ]);

  if (dashboardResult.status === "fulfilled") {
    dashboard.value = dashboardResult.value;
    if (!dashboard.value.guests.some((guest) => guest.bookingId === selectedBookingId.value)) {
      selectedBookingId.value = dashboard.value.guests[0]?.bookingId ?? null;
    }
  } else {
    dashboard.value = null;
    selectedBookingId.value = null;
    errorMessage.value = dashboardResult.reason instanceof Error
      ? dashboardResult.reason.message
      : "Не удалось загрузить список постояльцев.";
  }

  if (taskResult.status === "fulfilled") {
    tasks.value = taskResult.value;
  } else {
    tasks.value = [];
    taskErrorMessage.value = taskResult.reason instanceof Error
      ? taskResult.reason.message
      : "Не удалось загрузить задачи.";
  }

  loading.value = false;
  tasksLoading.value = false;
}

async function changeTaskStatus(task: DailyTask): Promise<void> {
  if (togglingTaskId.value !== null) return;

  togglingTaskId.value = task.id;
  taskErrorMessage.value = "";
  try {
    const updatedTask = await toggleTask(task.id);
    tasks.value = tasks.value.map((item) => item.id === updatedTask.id ? updatedTask : item);
  } catch (error) {
    taskErrorMessage.value = error instanceof Error ? error.message : "Не удалось изменить задачу.";
  } finally {
    togglingTaskId.value = null;
  }
}

function closeTaskForm(): void {
  taskFormOpen.value = false;
  editingTaskId.value = null;
  taskFormError.value = "";
  taskTitle.value = "";
  taskType.value = "CUSTOM";
  taskDate.value = selectedDate.value;
  taskTime.value = "";
  taskComment.value = "";
}

function openCreateTaskForm(): void {
  closeTaskForm();
  taskFormOpen.value = true;
}

function openEditTaskForm(task: DailyTask): void {
  editingTaskId.value = task.id;
  taskTitle.value = task.title;
  taskType.value = task.type;
  taskDate.value = task.taskDate;
  taskTime.value = task.scheduledTime ?? "";
  taskComment.value = task.comment ?? "";
  taskFormError.value = "";
  taskFormOpen.value = true;
}

async function saveTask(): Promise<void> {
  const guest = selectedGuest.value;
  if (!guest || !canManageTasks.value || taskSaving.value) return;

  taskSaving.value = true;
  taskFormError.value = "";
  const input: DailyTaskInput = {
    ...(editingTaskId.value === null ? { bookingId: guest.bookingId } : {}),
    title: taskTitle.value.trim(),
    type: taskType.value,
    taskDate: taskDate.value,
    scheduledTime: taskTime.value || null,
    comment: taskComment.value.trim() || null,
  };

  try {
    if (editingTaskId.value === null) {
      await createTask(input);
    } else {
      await updateTask(editingTaskId.value, input);
    }
    closeTaskForm();
    tasks.value = await getTasks(selectedDate.value);
  } catch (error) {
    taskFormError.value = error instanceof Error ? error.message : "Не удалось сохранить задачу.";
  } finally {
    taskSaving.value = false;
  }
}

async function removeTask(task: DailyTask): Promise<void> {
  if (task.status !== "PENDING" || taskSaving.value) return;
  taskSaving.value = true;
  taskErrorMessage.value = "";
  try {
    await deleteTask(task.id);
    tasks.value = tasks.value.filter((item) => item.id !== task.id);
  } catch (error) {
    taskErrorMessage.value = error instanceof Error ? error.message : "Не удалось удалить задачу.";
  } finally {
    taskSaving.value = false;
  }
}

watch(selectedDate, () => {
  selectedFilter.value = "all";
  closeTaskForm();
  void loadDashboard();
}, { immediate: true });

function selectFilter(filter: GuestFilter): void {
  closeTaskForm();
  selectedFilter.value = filter;
  if (!visibleGuests.value.some((guest) => guest.bookingId === selectedBookingId.value)) {
    selectedBookingId.value = visibleGuests.value[0]?.bookingId ?? null;
  }
}

function selectGuest(bookingId: number): void {
  selectedBookingId.value = bookingId;
  closeTaskForm();
}
</script>

<template>
  <AdminShell>
    <main class="dashboard-page">
      <div class="page-heading">
        <h1>Список постояльцев на день</h1>
        <label class="dashboard-date-control">
          <span>{{ formatLongSelectedDate(selectedDate) }}</span>
          <input v-model="selectedDate" type="date" aria-label="Дата дашборда">
        </label>
      </div>

      <div class="filters" aria-label="Фильтр постояльцев">
        <span class="section-label">Статус</span>
        <button
          type="button"
          :class="['filter-chip', 'filter-chip--all', { selected: selectedFilter === 'all' }]"
          @click="selectFilter('all')"
        >
          Все питомцы · {{ dashboard?.summary.total ?? 0 }}
        </button>
        <button
          type="button"
          :class="['filter-chip', 'filter-chip--arrival', { selected: selectedFilter === 'arrivals' }]"
          @click="selectFilter('arrivals')"
        >
          Заехали · {{ dashboard?.summary.arrivals ?? 0 }}
        </button>
        <button
          type="button"
          :class="['filter-chip', 'filter-chip--departure', { selected: selectedFilter === 'departures' }]"
          @click="selectFilter('departures')"
        >
          Выезжают · {{ dashboard?.summary.departures ?? 0 }}
        </button>
        <button
          type="button"
          :class="['filter-chip', 'filter-chip--care', { selected: selectedFilter === 'care' }]"
          @click="selectFilter('care')"
        >
          На лечении · {{ careGuests.length }}
        </button>
      </div>

      <p v-if="errorMessage" class="error-message" role="alert">{{ errorMessage }}</p>

      <div class="dashboard-columns">
        <section class="guest-section" aria-label="Постояльцы">
          <h2 class="section-label">Питомцы · {{ visibleGuests.length }}</h2>
          <div class="guest-list">
            <p v-if="loading" class="empty-state">Загружаем постояльцев…</p>
            <p v-else-if="!visibleGuests.length" class="empty-state">На выбранную дату постояльцев нет.</p>
            <button
              v-for="guest in visibleGuests"
              :key="guest.bookingId"
              type="button"
              :class="['guest-card', guestAccentClass(guest), { active: guest.bookingId === selectedGuest?.bookingId }]"
              @click="selectGuest(guest.bookingId)"
            >
              <span class="guest-card__main">
                <strong>{{ guest.petName }}</strong>
                <small>{{ petTypeLabel(guest.petType) }}<template v-if="guest.breed"> · {{ guest.breed }}</template> · {{ guest.boxName || "Бокс не назначен" }} · Бронь №{{ guest.bookingId }}</small>
                <small>{{ formatCompactDateRange(guest.checkInDate, guest.checkOutDate) }}</small>
                <small v-if="guest.taskCount > guest.completedTaskCount" class="guest-card__task-warning">Не все задачи на сегодня выполнены</small>
              </span>
              <span class="guest-card__statuses"><span v-for="badge in statusBadges(guest)" :key="badge.label" :class="['status', badge.className]">{{ badge.label }}</span></span>
            </button>
          </div>
        </section>

        <section class="detail-section" aria-label="Информация о питомце">
          <h2 class="section-label">Информация о питомце</h2>
          <template v-if="selectedGuest">
          <article class="guest-detail">
            <div class="detail-heading">
              <div class="avatar">{{ selectedGuest.petName.slice(0, 1).toUpperCase() }}</div>
              <div>
                <h3>{{ selectedGuest.petName }}</h3>
                <p>{{ petTypeLabel(selectedGuest.petType) }}<template v-if="selectedGuest.breed"> · {{ selectedGuest.breed }}</template> · {{ selectedGuest.boxName || "Бокс не назначен" }} · Бронь №{{ selectedGuest.bookingId }}</p>
              </div>
              <span class="detail-heading__statuses"><span v-for="badge in statusBadges(selectedGuest)" :key="badge.label" :class="['status', badge.className]">{{ badge.label }}</span></span>
            </div>

            <div class="detail-grid">
              <div>
                <span class="section-label">Даты пребывания</span>
                <p>{{ formatDetailDateRange(selectedGuest.checkInDate, selectedGuest.checkOutDate) }}</p>
              </div>
              <div>
                <span class="section-label">Хозяин питомца</span>
                <p>{{ selectedGuest.ownerName }}</p>
                <a :href="`tel:${selectedGuest.ownerPhone}`">Тел. {{ formatPhone(selectedGuest.ownerPhone) }}</a>
              </div>
            </div>

            <div class="note-block">
              <h4>Комментарий владельца</h4>
              <p>{{ selectedGuest.ownerComment || "Не заполнено." }}</p>
            </div>

          </article>
            <section class="task-panel" aria-label="Задачи на день">
              <header>
                <h4>Задачи на день</h4>
                <span class="task-summary">{{ guestTaskSummary }}</span>
                <button v-if="canManageTasks" type="button" class="task-action task-action--link" @click="openCreateTaskForm">
                  Добавить задачу
                </button>
              </header>
              <p v-if="taskErrorMessage" class="task-error" role="alert">{{ taskErrorMessage }}</p>
              <form v-if="taskFormOpen" class="task-form" @submit.prevent="saveTask">
                <h5>{{ editingTaskId === null ? "Новая задача" : "Редактирование задачи" }}</h5>
                <label>
                  Название
                  <input v-model="taskTitle" required maxlength="255" autocomplete="off">
                </label>
                <div class="task-form__row">
                  <label>
                    Тип
                    <select v-model="taskType">
                      <option value="FEEDING">Кормление</option>
                      <option value="DIET">Диета</option>
                      <option value="WALKING">Прогулка</option>
                      <option value="HEALTH_CHECK">Осмотр здоровья</option>
                      <option value="MEDICATION">Лекарство</option>
                      <option value="CUSTOM">Другое</option>
                    </select>
                  </label>
                  <label>
                    Дата
                    <input
                      v-model="taskDate"
                      type="date"
                      required
                      :min="selectedGuest.checkInDate"
                      :max="lastTaskDate"
                    >
                  </label>
                  <label>
                    Время
                    <input v-model="taskTime" type="time">
                  </label>
                </div>
                <label>
                  Комментарий
                  <textarea v-model="taskComment" maxlength="2000" rows="2"></textarea>
                </label>
                <p v-if="taskFormError" class="task-error" role="alert">{{ taskFormError }}</p>
                <div class="task-form__actions">
                  <button type="button" class="task-action task-action--quiet" :disabled="taskSaving" @click="closeTaskForm">
                    Отмена
                  </button>
                  <button type="submit" class="task-action" :disabled="taskSaving || !taskTitle.trim() || !taskDate">
                    {{ taskSaving ? "Сохраняем…" : "Сохранить" }}
                  </button>
                </div>
              </form>
              <p v-if="tasksLoading" class="task-empty">Загружаем задачи…</p>
              <p v-else-if="!guestTasks.length" class="task-empty">На этот день задач нет.</p>
              <ul v-else class="task-list">
                <li v-for="task in guestTasks" :key="task.id" :class="{ completed: task.status === 'COMPLETED' }">
                  <label>
                    <input
                      type="checkbox"
                      :checked="task.status === 'COMPLETED'"
                      :disabled="togglingTaskId !== null"
                      @change="changeTaskStatus(task)"
                    >
                    <span class="task-copy">
                      <strong>{{ task.title }}</strong>
                      <small v-if="task.scheduledTime">{{ task.scheduledTime }}</small>
                      <small v-if="task.comment">{{ task.comment }}</small>
                    </span>
                  </label>
                  <span class="task-status">
                    {{ task.status === "COMPLETED" ? "Выполнено" : "Не выполнено" }}
                  </span>
                  <span v-if="canManageTasks && task.status === 'PENDING'" class="task-row-actions">
                    <button type="button" class="task-link" :disabled="taskSaving" @click="openEditTaskForm(task)">Изменить</button>
                    <button type="button" class="task-link task-link--danger" :disabled="taskSaving" @click="removeTask(task)">Удалить</button>
                  </span>
                </li>
              </ul>
            </section>
          </template>
          <div v-else class="guest-detail empty-detail">
            <p v-if="loading">Загружаем данные…</p>
            <p v-else>Выберите питомца из списка.</p>
          </div>
        </section>
      </div>
    </main>
  </AdminShell>
</template>

<style scoped>
.dashboard-page {
  width: min(1192px, 82vw);
  margin: 0 auto;
  padding: 44px 0 34px;
}

.page-heading {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 20px;
  margin-bottom: 32px;
}

.page-heading h1 {
  margin: 0;
  font-size: 24px;
}

.dashboard-date-control {
  position: relative;
  display: flex;
  width: 194px;
  height: 42px;
  align-items: center;
  justify-content: space-between;
  padding: 0 12px;
  border: 1px solid #dfe4ec;
  border-radius: 8px;
  color: #29364a;
  background: #f6f7fa;
  font-size: 12px;
  cursor: pointer;
}

.dashboard-date-control::after {
  width: 17px;
  height: 17px;
  flex: 0 0 auto;
  background: center / contain no-repeat url("data:image/svg+xml,%3Csvg xmlns='http://www.w3.org/2000/svg' width='20' height='20' viewBox='0 0 20 20' fill='none' stroke='%23101318' stroke-width='1.8'%3E%3Crect x='3' y='4.5' width='14' height='13' rx='1.5'/%3E%3Cpath d='M6.5 2.5v4M13.5 2.5v4M3 8h14'/%3E%3C/svg%3E");
  content: "";
}

.dashboard-date-control input {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
  opacity: 0;
  cursor: pointer;
}

.section-label {
  color: #69758b;
  font-size: 11px;
  font-weight: 700;
  text-transform: uppercase;
}

.filters {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 10px;
  margin-bottom: 24px;
}

.filters button {
  padding: 9px 14px;
  border: 0;
  border-radius: 7px;
  color: #39465b;
  background: #eef1f5;
  font: inherit;
  font-size: 13px;
  cursor: pointer;
}

.filters button.selected {
  color: #fff;
  background: #202a3a;
}

.filter-chip--arrival:not(.selected) { color: #287c5b; background: #e7f4ed; }
.filter-chip--departure:not(.selected) { color: #a26d00; background: #fff3d8; }
.filter-chip--care:not(.selected) { color: #3e71df; background: #e5ecff; }

.dashboard-columns {
  display: grid;
  grid-template-columns: minmax(300px, 0.8fr) minmax(0, 1.2fr);
  gap: 22px;
}

.guest-section,
.detail-section {
  min-width: 0;
}

.guest-section h2,
.detail-section h2 {
  margin: 0 0 10px;
}

.guest-list,
.guest-detail {
  overflow: auto;
  min-height: 0;
  max-height: 620px;
  padding: 10px;
  border: 1px solid #dfe4ec;
  border-radius: 10px;
  background: #fff;
}

.guest-list {
  display: flex;
  flex-direction: column;
  gap: 9px;
  max-height: 540px;
}

.guest-card {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: 12px;
  padding: 11px 12px 11px 10px;
  border: 1px solid #e1e5eb;
  border-left-width: 3px;
  border-radius: 8px;
  color: #29364a;
  background: #fff;
  text-align: left;
  cursor: pointer;
}

.guest-card.active {
  border-color: #3b6ff5;
  background: #eef3ff;
}

.guest-card--arrival { border-left-color: #2f9b5b; }
.guest-card--departure { border-left-color: #c58a16; }
.guest-card--care { border-left-color: #4479ee; }
.guest-card.active.guest-card--arrival { border-left-color: #2f9b5b; }
.guest-card.active.guest-card--departure { border-left-color: #c58a16; }
.guest-card.active.guest-card--care { border-left-color: #4479ee; }

.guest-card__main {
  display: grid;
  min-width: 0;
  flex: 1;
  gap: 7px;
}

.guest-card__main strong {
  font-size: 15px;
}

.guest-card__main small {
  color: #68758b;
  font-size: 12px;
}

.guest-card__main small:first-of-type { overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.guest-card__task-warning { color: #e85a43 !important; font-size: 9px !important; line-height: 1.25; }
.guest-card__statuses,.detail-heading__statuses { display: flex; flex: 0 0 auto; align-items: center; justify-content: flex-end; gap: 5px; }
.guest-card__statuses { flex-wrap: wrap; }

.status {
  flex-shrink: 0;
  padding: 6px 9px;
  border-radius: 6px;
  font-size: 11px;
}

.status--arrival {
  color: #287c5b;
  background: #e7f4ed;
}

.status--care { color: #3e71df; background: #e5ecff; }
.status--confirmed { color: #3e71df; background: #e5ecff; }

.status--departure {
  color: #9a6200;
  background: #fff4dc;
}

.status--checked-in {
  color: #16764d;
  background: #e8f5ee;
}

.detail-heading {
  display: flex;
  align-items: center;
  gap: 14px;
  padding-bottom: 16px;
  border-bottom: 1px solid #dfe4ec;
}

.avatar {
  display: grid;
  width: 48px;
  height: 48px;
  flex-shrink: 0;
  place-items: center;
  border-radius: 10px;
  color: #29364a;
  background: #f3f5f8;
  font-size: 20px;
  font-weight: 700;
}

.detail-heading h3 {
  margin: 0 0 5px;
  font-size: 21px;
}

.detail-heading p {
  margin: 0;
  color: #68758b;
  font-size: 12px;
}

.detail-heading__statuses {
  margin-left: auto;
}

.detail-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 18px;
  padding: 18px 0;
  border-bottom: 1px solid #dfe4ec;
}

.detail-grid p {
  margin: 7px 0 4px;
  color: #29364a;
  font-size: 15px;
}

.detail-grid a {
  color: #68758b;
  font-size: 12px;
  text-decoration: none;
}

.note-block,
.care-note {
  margin-top: 18px;
}

.note-block h4,
.care-note h4 {
  margin: 0 0 9px;
  font-size: 14px;
}

.note-block p,
.care-note p {
  margin: 0;
  padding: 14px;
  border-radius: 8px;
  color: #3d4a60;
  background: #f6f7fa;
  font-size: 13px;
  line-height: 1.6;
  white-space: pre-wrap;
}

.care-note p + p {
  margin-top: 8px;
}

.task-panel {
  margin-top: 14px;
  padding: 0 12px 8px;
  border: 1px solid #dfe4ec;
  border-radius: 10px;
  background: #fff;
}

.task-panel header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 12px;
  padding: 14px 0;
}

.task-panel header h4 {
  margin: 0;
  font-size: 15px;
}

.task-summary { margin-left: auto; }
.task-panel .task-action--link { flex: 0 0 auto; margin-left: 12px; font-size: 11px; }

.task-action {
  padding: 8px 11px;
  border: 0;
  border-radius: 6px;
  color: #fff;
  background: #202a3a;
  font: inherit;
  font-size: 12px;
  cursor: pointer;
}

.task-action:disabled,
.task-link:disabled {
  cursor: not-allowed;
  opacity: 0.55;
}

.task-action--quiet {
  color: #39465b;
  background: #eef1f5;
}

.task-action--link { padding: 4px 0; color: #315fc9; background: transparent; text-decoration: underline; }

.task-form {
  display: grid;
  gap: 12px;
  margin-bottom: 14px;
  padding: 14px;
  border: 1px solid #dfe4ec;
  border-radius: 8px;
  background: #f9fafc;
}

.task-form h5 {
  margin: 0;
  font-size: 14px;
}

.task-form label {
  display: grid;
  gap: 5px;
  color: #57647a;
  font-size: 11px;
  font-weight: 600;
}

.task-form input,
.task-form select,
.task-form textarea {
  width: 100%;
  min-width: 0;
  padding: 8px 9px;
  border: 1px solid #dfe4ec;
  border-radius: 6px;
  color: #29364a;
  background: #fff;
  font: inherit;
  font-size: 13px;
}

.task-form__row {
  display: grid;
  grid-template-columns: 1.2fr 1fr 0.8fr;
  gap: 10px;
}

.task-form__actions {
  display: flex;
  justify-content: flex-end;
  gap: 8px;
}

.task-panel header span,
.task-status {
  color: #68758b;
  font-size: 11px;
}

.task-list {
  margin: 0;
  padding: 0;
  list-style: none;
}

.task-list li {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 12px;
  min-height: 52px;
  padding: 10px 0;
  border-top: 1px solid #e4e8ee;
}

.task-row-actions {
  display: flex;
  flex-shrink: 0;
  gap: 8px;
}

.task-link {
  padding: 3px 0;
  border: 0;
  color: #315fc9;
  background: transparent;
  font: inherit;
  font-size: 11px;
  cursor: pointer;
}

.task-link--danger {
  color: #a9322e;
}

.task-list label {
  display: flex;
  align-items: flex-start;
  gap: 10px;
  cursor: pointer;
}

.task-list input {
  width: 17px;
  height: 17px;
  margin: 2px 0 0;
  accent-color: #20815a;
}

.task-copy {
  display: grid;
  gap: 4px;
}

.task-copy strong {
  color: #29364a;
  font-size: 13px;
  font-weight: 500;
}

.task-copy small {
  color: #68758b;
  font-size: 11px;
}

.task-list li.completed .task-copy strong {
  color: #768195;
  text-decoration: line-through;
}

.task-empty,
.task-error {
  margin: 0;
  padding: 12px 0;
  color: #68758b;
  font-size: 12px;
}

.task-error {
  color: #a9322e;
}

.empty-state,
.empty-detail {
  display: grid;
  flex: 1;
  place-items: center;
  color: #718096;
  font-size: 13px;
}

.error-message {
  margin: 0 0 14px;
  padding: 10px 12px;
  border-radius: 8px;
  color: #a9322e;
  background: #fff0ef;
  font-size: 13px;
}

@media (max-width: 850px) {
  .dashboard-page {
    width: calc(100% - 36px);
  }

  .dashboard-columns {
    grid-template-columns: 1fr;
  }
}

@media (max-width: 600px) {
  .dashboard-page {
    width: calc(100% - 26px);
    padding-top: 28px;
  }

  .page-heading {
    align-items: flex-start;
    flex-direction: column;
    margin-bottom: 24px;
  }

  .page-heading h1 {
    font-size: 22px;
  }

  .detail-grid {
    grid-template-columns: 1fr;
  }

  .guest-card {
    flex-direction: column;
  }

  .task-list li {
    align-items: flex-start;
    flex-wrap: wrap;
  }

  .task-form__row {
    grid-template-columns: 1fr;
  }
}
</style>
