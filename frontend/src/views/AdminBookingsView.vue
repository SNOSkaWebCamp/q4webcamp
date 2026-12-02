<script setup lang="ts">
import { computed, onMounted, ref } from "vue";
import AdminShell from "../components/AdminShell.vue";
import { getBookings, getBoxes, getPets, type BookingRecord, type BoxRecord, type PetRecord, type BookingStatus } from "../api/crm";

const bookings = ref<BookingRecord[]>([]);
const pets = ref<PetRecord[]>([]);
const boxes = ref<BoxRecord[]>([]);
const loading = ref(false);
const errorMessage = ref("");
const statusFilter = ref<BookingStatus | "all">("all");
const fromDate = ref("");
const toDate = ref("");
const petFilter = ref("all");
const boxFilter = ref("all");

const petById = computed(() => new Map(pets.value.map((pet) => [pet.id, pet])));
const boxById = computed(() => new Map(boxes.value.map((box) => [box.id, box])));
const filteredBookings = computed(() => bookings.value
  .filter((booking) => statusFilter.value === "all" || booking.status === statusFilter.value)
  .filter((booking) => !fromDate.value || booking.checkInDate >= fromDate.value)
  .filter((booking) => !toDate.value || booking.checkInDate <= toDate.value)
  .filter((booking) => petFilter.value === "all" || booking.petId === Number(petFilter.value))
  .filter((booking) => {
    if (boxFilter.value === "all") return true;
    if (boxFilter.value === "unassigned") return booking.boxId === null;
    return booking.boxId === Number(boxFilter.value);
  })
  .sort((a, b) => b.checkInDate.localeCompare(a.checkInDate) || b.id - a.id));

const hasFilters = computed(() => statusFilter.value !== "all" || fromDate.value !== "" || toDate.value !== "" || petFilter.value !== "all" || boxFilter.value !== "all");

async function loadBookings(): Promise<void> {
  loading.value = true;
  errorMessage.value = "";
  try {
    const [bookingData, petData, boxData] = await Promise.all([getBookings(), getPets(), getBoxes()]);
    bookings.value = bookingData;
    pets.value = petData;
    boxes.value = boxData;
  } catch (error) {
    errorMessage.value = error instanceof Error ? error.message : "Не удалось загрузить заявки.";
  } finally {
    loading.value = false;
  }
}

function clearFilters(): void {
  statusFilter.value = "all";
  fromDate.value = "";
  toDate.value = "";
  petFilter.value = "all";
  boxFilter.value = "all";
}

function statusLabel(status: BookingStatus): string {
  const labels: Record<BookingStatus, string> = {
    PENDING: "Новая",
    CONFIRMED: "Подтверждена",
    CHECKED_IN: "Заселён",
    CHECKED_OUT: "Выселен",
    CANCELLED: "Отменена",
  };
  return labels[status];
}

function statusClass(status: BookingStatus): string {
  return `booking-status--${status.toLowerCase().replaceAll("_", "-")}`;
}

function petTypeLabel(type: PetRecord["type"]): string {
  return type === "DOG" ? "Собака" : "Кот";
}

function formatDate(value: string): string {
  const [year, month, day] = value.split("-").map(Number);
  return new Intl.DateTimeFormat("ru-RU", { day: "2-digit", month: "short", year: "numeric" })
    .format(new Date(year, month - 1, day, 12));
}

onMounted(() => void loadBookings());
</script>

<template>
  <AdminShell>
    <main class="bookings-page">
      <header class="bookings-heading">
        <div>
          <p class="eyebrow">Администрирование</p>
          <h1>Заявки на проживание</h1>
        </div>
        <button type="button" class="refresh-button" :disabled="loading" @click="loadBookings">
          {{ loading ? "Загружаем…" : "Обновить" }}
        </button>
      </header>

      <section class="booking-filters" aria-label="Фильтры заявок">
        <label>
          Статус
          <select v-model="statusFilter">
            <option value="all">Все статусы</option>
            <option value="PENDING">Новые</option>
            <option value="CONFIRMED">Подтверждённые</option>
            <option value="CHECKED_IN">Заселённые</option>
            <option value="CHECKED_OUT">Выселенные</option>
            <option value="CANCELLED">Отменённые</option>
          </select>
        </label>
        <label>
          Заезд с
          <input v-model="fromDate" type="date" :max="toDate || undefined">
        </label>
        <label>
          Заезд по
          <input v-model="toDate" type="date" :min="fromDate || undefined">
        </label>
        <label>
          Питомец
          <select v-model="petFilter">
            <option value="all">Все питомцы</option>
            <option v-for="pet in pets" :key="pet.id" :value="String(pet.id)">
              {{ pet.name }} · {{ petTypeLabel(pet.type) }}
            </option>
          </select>
        </label>
        <label>
          Бокс
          <select v-model="boxFilter">
            <option value="all">Все боксы</option>
            <option value="unassigned">Бокс не назначен</option>
            <option v-for="box in boxes" :key="box.id" :value="String(box.id)">
              {{ box.name }}{{ box.isActive ? "" : " · неактивен" }}
            </option>
          </select>
        </label>
        <button v-if="hasFilters" type="button" class="clear-filters" @click="clearFilters">Сбросить фильтры</button>
      </section>

      <p v-if="errorMessage" class="error-state" role="alert">
        {{ errorMessage }}
        <button type="button" @click="loadBookings">Повторить</button>
      </p>

      <section class="booking-results" aria-live="polite">
        <div class="results-heading">
          <h2>Список заявок</h2>
          <span v-if="!loading && !errorMessage">{{ filteredBookings.length }} из {{ bookings.length }}</span>
        </div>
        <p v-if="loading" class="results-message">Загружаем заявки…</p>
        <p v-else-if="!errorMessage && bookings.length === 0" class="results-message">
          Заявок пока нет.
        </p>
        <p v-else-if="!errorMessage && filteredBookings.length === 0" class="results-message">
          По выбранным фильтрам заявок нет.
        </p>
        <div v-else-if="!errorMessage" class="table-scroll">
          <table>
            <thead>
              <tr>
                <th scope="col">Заявка</th>
                <th scope="col">Питомец</th>
                <th scope="col">Даты проживания</th>
                <th scope="col">Бокс</th>
                <th scope="col">Статус</th>
                <th scope="col">Пожелания</th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="booking in filteredBookings" :key="booking.id">
                <td class="booking-id"><RouterLink :to="`/admin/bookings/${booking.id}`">#{{ booking.id }}</RouterLink></td>
                <td>
                  <strong>{{ petById.get(booking.petId)?.name || `Питомец #${booking.petId}` }}</strong>
                  <small v-if="petById.get(booking.petId)">
                    {{ petTypeLabel(petById.get(booking.petId)!.type) }}
                    <template v-if="petById.get(booking.petId)?.breed"> · {{ petById.get(booking.petId)?.breed }}</template>
                  </small>
                </td>
                <td>{{ formatDate(booking.checkInDate) }} — {{ formatDate(booking.checkOutDate) }}</td>
                <td>
                  <template v-if="booking.boxId !== null">
                    {{ boxById.get(booking.boxId)?.name || `Бокс #${booking.boxId}` }}
                  </template>
                  <span v-else class="muted">Не назначен</span>
                </td>
                <td><span :class="['booking-status', statusClass(booking.status)]">{{ statusLabel(booking.status) }}</span></td>
                <td class="booking-comment">{{ booking.ownerComment || "—" }}</td>
              </tr>
            </tbody>
          </table>
        </div>
      </section>
    </main>
  </AdminShell>
</template>

<style scoped>
.bookings-page {
  width: min(1192px, calc(100% - 64px));
  margin: 0 auto;
  padding: 38px 0 48px;
  color: #202a3a;
  font-family: Arial, Helvetica, sans-serif;
}

.bookings-heading,
.results-heading {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 16px;
}

.bookings-heading { margin-bottom: 24px; }
.eyebrow { margin: 0 0 6px; color: #748096; font-size: 11px; font-weight: 700; text-transform: uppercase; }
h1 { margin: 0; font-size: 28px; }

.refresh-button,
.clear-filters {
  padding: 9px 13px;
  border: 1px solid #dfe4ec;
  border-radius: 7px;
  color: #29364a;
  background: #fff;
  font: inherit;
  font-size: 13px;
  cursor: pointer;
}
.refresh-button:disabled { opacity: 0.6; cursor: wait; }

.booking-filters {
  display: flex;
  flex-wrap: wrap;
  align-items: end;
  gap: 12px;
  margin-bottom: 24px;
  padding: 16px;
  border: 1px solid #e1e5eb;
  border-radius: 10px;
  background: #f9fafc;
}
.booking-filters label { display: grid; min-width: 140px; gap: 6px; color: #69758b; font-size: 11px; font-weight: 700; }
.booking-filters select,
.booking-filters input {
  min-width: 0;
  height: 38px;
  padding: 7px 9px;
  border: 1px solid #dfe4ec;
  border-radius: 6px;
  color: #29364a;
  background: #fff;
  font: inherit;
  font-size: 13px;
}
.clear-filters { height: 38px; }

.error-state {
  display: flex;
  justify-content: space-between;
  gap: 14px;
  margin: 0 0 18px;
  padding: 12px 14px;
  border-radius: 8px;
  color: #a9322e;
  background: #fff0ef;
  font-size: 13px;
}
.error-state button { border: 0; color: inherit; background: transparent; font: inherit; text-decoration: underline; cursor: pointer; }

.booking-results { border: 1px solid #dfe4ec; border-radius: 10px; background: #fff; }
.results-heading { min-height: 54px; padding: 0 16px; border-bottom: 1px solid #e7eaf0; }
.results-heading h2 { margin: 0; font-size: 15px; }
.results-heading span { color: #748096; font-size: 12px; }
.results-message { margin: 0; padding: 42px 16px; color: #748096; text-align: center; font-size: 13px; }
.table-scroll { overflow-x: auto; }
table { width: 100%; border-collapse: collapse; text-align: left; }
th { padding: 11px 14px; color: #748096; background: #fbfcfd; font-size: 10px; letter-spacing: 0.04em; text-transform: uppercase; white-space: nowrap; }
td { padding: 13px 14px; border-top: 1px solid #edf0f4; color: #364257; font-size: 12px; vertical-align: top; }
td strong, td small { display: block; }
td strong { color: #29364a; font-size: 13px; }
td small { margin-top: 4px; color: #748096; font-size: 11px; }
.booking-id { color: #748096; white-space: nowrap; }
.booking-id a { color: #315fc9; font-weight: 700; text-decoration: none; }
.booking-id a:hover { text-decoration: underline; }
.booking-comment { min-width: 160px; max-width: 260px; white-space: pre-wrap; }
.muted { color: #8792a4; }
.booking-status { display: inline-block; padding: 5px 8px; border-radius: 6px; font-size: 11px; white-space: nowrap; }
.booking-status--pending { color: #946200; background: #fff4dc; }
.booking-status--confirmed { color: #315fc9; background: #edf3ff; }
.booking-status--checked-in { color: #16764d; background: #e8f5ee; }
.booking-status--checked-out { color: #5f6b7d; background: #eef1f5; }
.booking-status--cancelled { color: #a9322e; background: #fff0ef; }

@media (max-width: 700px) {
  .bookings-page { width: calc(100% - 28px); padding-top: 28px; }
  h1 { font-size: 23px; }
  .booking-filters { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); }
  .booking-filters label { min-width: 0; }
  .booking-filters .clear-filters { grid-column: 1 / -1; }
  th, td { padding: 11px 10px; }
}
</style>
