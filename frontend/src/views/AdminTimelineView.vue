<script setup lang="ts">
import { computed, ref, watch } from "vue";
import AdminShell from "../components/AdminShell.vue";
import { getTimeline, type TimelineBooking, type TimelineBox } from "../api/crm";

function currentMonth(): string {
  const date = new Date();
  return `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, "0")}`;
}

function monthString(date: Date): string {
  return `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, "0")}`;
}

function localDate(value: string): Date {
  const [year, month, day] = value.split("-").map(Number);
  return new Date(year, month - 1, day, 12);
}

function isoDate(date: Date): string {
  const year = date.getFullYear();
  const month = String(date.getMonth() + 1).padStart(2, "0");
  const day = String(date.getDate()).padStart(2, "0");
  return `${year}-${month}-${day}`;
}

function addDays(date: Date, count: number): Date {
  const result = new Date(date);
  result.setDate(result.getDate() + count);
  return result;
}

const monthValue = ref(currentMonth());
const page = ref(0);
const pageAfterMonthChange = ref<number | null>(null);
const timeline = ref<{ boxes: TimelineBox[] } | null>(null);
const loading = ref(false);
const errorMessage = ref("");

const monthStart = computed(() => localDate(`${monthValue.value}-01`));
const visibleStart = computed(() => addDays(monthStart.value, page.value * 10));
const visibleDates = computed(() => Array.from({ length: 10 }, (_, index) => addDays(visibleStart.value, index)));
const requestFrom = computed(() => isoDate(visibleStart.value));
const requestTo = computed(() => isoDate(visibleDates.value[9]));
const monthLabel = computed(() => new Intl.DateTimeFormat("ru-RU", {
  month: "long",
  year: "numeric",
}).format(monthStart.value));
const today = isoDate(new Date());
const todayIndex = computed(() => visibleDates.value.findIndex((date) => isoDate(date) === today));

function formatDay(date: Date): string {
  return new Intl.DateTimeFormat("ru-RU", { day: "2-digit" }).format(date);
}

function weekday(date: Date): string {
  return new Intl.DateTimeFormat("ru-RU", { weekday: "short" }).format(date).replace(".", "");
}

function formatBoxCount(count: number): string {
  const lastTwoDigits = count % 100;
  const lastDigit = count % 10;
  const noun = lastTwoDigits >= 11 && lastTwoDigits <= 14
    ? "боксов"
    : lastDigit === 1
      ? "бокс"
      : lastDigit >= 2 && lastDigit <= 4
        ? "бокса"
        : "боксов";
  return `${count} ${noun}`;
}

function formatDate(value: string): string {
  return new Intl.DateTimeFormat("ru-RU", {
    day: "2-digit",
    month: "short",
    year: "numeric",
  }).format(localDate(value)).replace(" г.", "");
}

function formatBookingRange(startValue: string, endValue: string): string {
  const start = localDate(startValue);
  const end = localDate(endValue);
  const startDay = new Intl.DateTimeFormat("ru-RU", { day: "2-digit" }).format(start);
  const endDay = new Intl.DateTimeFormat("ru-RU", { day: "2-digit" }).format(end);
  if (start.getMonth() === end.getMonth() && start.getFullYear() === end.getFullYear()) {
    const monthYear = new Intl.DateTimeFormat("ru-RU", { month: "short", year: "numeric" }).format(end);
    return `${startDay} — ${endDay} ${monthYear}`;
  }
  return `${formatDate(startValue)} — ${formatDate(endValue)}`;
}

function statusClass(status: TimelineBooking["status"]): string {
  return `timeline-booking--${status.toLowerCase()}`;
}

function bookingStyle(booking: TimelineBooking): Record<string, string> {
  const start = localDate(requestFrom.value);
  const firstDay = localDate(booking.checkInDate);
  const lastDay = localDate(booking.checkOutDate);
  const startIndex = Math.max(0, Math.round((firstDay.getTime() - start.getTime()) / 86400000));
  const endIndex = Math.min(9, Math.round((lastDay.getTime() - start.getTime()) / 86400000));
  const width = Math.max(1, endIndex - startIndex + 1);
  return {
    left: `${startIndex * 10}%`,
    width: `${width * 10}%`,
  };
}

async function load(): Promise<void> {
  loading.value = true;
  errorMessage.value = "";
  try {
    timeline.value = await getTimeline(requestFrom.value, requestTo.value);
  } catch (error) {
    errorMessage.value = error instanceof Error ? error.message : "Не удалось загрузить таймлайн.";
  } finally {
    loading.value = false;
  }
}

watch(monthValue, () => {
  page.value = pageAfterMonthChange.value ?? 0;
  pageAfterMonthChange.value = null;
});

watch([requestFrom, requestTo], () => {
  void load();
}, { immediate: true });

function shiftPage(direction: number): void {
  if (direction < 0 && page.value === 0) {
    const previousMonth = new Date(monthStart.value.getFullYear(), monthStart.value.getMonth() - 1, 1);
    const previousMonthLength = new Date(
      previousMonth.getFullYear(),
      previousMonth.getMonth() + 1,
      0,
    ).getDate();
    pageAfterMonthChange.value = Math.floor((previousMonthLength - 1) / 10);
    monthValue.value = monthString(previousMonth);
    return;
  }

  page.value = Math.max(0, page.value + direction);
  const monthLength = new Date(
    monthStart.value.getFullYear(),
    monthStart.value.getMonth() + 1,
    0,
  ).getDate();

  if (direction > 0 && page.value * 10 >= monthLength) {
    monthValue.value = monthString(new Date(monthStart.value.getFullYear(), monthStart.value.getMonth() + 1, 1));
  }
}
</script>

<template>
  <AdminShell>
    <main class="timeline-page">
      <div class="page-heading">
        <h1>Таймлайн</h1>
        <div class="month-control">
          <button type="button" aria-label="Предыдущий период" @click="shiftPage(-1)">‹</button>
          <label>
            <span>{{ monthLabel }}</span>
            <input v-model="monthValue" type="month" aria-label="Выбрать месяц">
          </label>
          <button type="button" aria-label="Следующий период" @click="shiftPage(1)">›</button>
        </div>
      </div>

      <div class="toolbar">
        <span class="section-label">Календарь с бронями</span>
        <div class="legend" aria-label="Статусы бронирований">
          <span class="legend-pill pending">Новая</span>
          <span class="legend-pill confirmed">Подтверждена</span>
          <span class="legend-pill checked-in">Заселено</span>
          <span class="legend-pill checked-out">Выселено</span>
        </div>
      </div>

      <p v-if="errorMessage" class="error-message" role="alert">{{ errorMessage }}</p>

      <section class="timeline" aria-label="Занятость боксов">
        <div class="month-row">
          <div></div>
          <div>{{ monthLabel }}</div>
        </div>

        <div class="date-row">
          <div class="box-heading">
            <strong>Боксы · Тип</strong>
            <small>{{ formatBoxCount(timeline?.boxes.length ?? 0) }}</small>
          </div>
          <div class="date-track">
            <div
              v-for="date in visibleDates"
              :key="isoDate(date)"
              :class="['date-cell', { weekend: date.getDay() === 0 || date.getDay() === 6, today: isoDate(date) === today }]"
            >
              <strong>{{ formatDay(date) }}</strong>
              <small>{{ weekday(date) }}</small>
            </div>
          </div>
        </div>

        <div v-if="loading && !timeline" class="empty-state">Загружаем брони…</div>
        <div v-else-if="timeline?.boxes.length" class="box-list">
          <div v-for="box in timeline.boxes" :key="box.id" class="box-row">
            <div class="box-name">
              <span>{{ box.name }} · {{ ({ S: "Малый", M: "Средний", L: "Большой" })[box.size] }}</span>
              <small v-if="!box.isActive">Неактивен</small>
            </div>

            <div class="booking-track">
              <div
                v-for="(date, index) in visibleDates"
                :key="isoDate(date)"
                :class="['date-column', { weekend: date.getDay() === 0 || date.getDay() === 6, today: isoDate(date) === today }]"
                :style="{ gridColumn: String(index + 1) }"
              ></div>
              <div v-if="todayIndex >= 0" class="today-line" :style="{ left: `${(todayIndex + 0.5) * 10}%` }"></div>
              <div
                v-for="booking in box.bookings.filter((item) => item.status !== 'CANCELLED' && item.checkInDate <= requestTo && item.checkOutDate >= requestFrom)"
                :key="booking.id"
                :class="['booking-bar', statusClass(booking.status)]"
                :style="bookingStyle(booking)"
                :title="`${booking.petName}: ${formatDate(booking.checkInDate)} — ${formatDate(booking.checkOutDate)}`"
              >
                <strong>{{ booking.petName }}</strong>
                <small>{{ formatBookingRange(booking.checkInDate, booking.checkOutDate) }}</small>
              </div>
            </div>
          </div>
        </div>
        <div v-else-if="!loading" class="empty-state"><span>На этот период боксов нет.</span><RouterLink to="/admin/boxes">Добавить боксы</RouterLink></div>
      </section>

      <p class="period-note">{{ formatDate(requestFrom) }} — {{ formatDate(requestTo) }}</p>
    </main>
  </AdminShell>
</template>

<style scoped>
.timeline-page {
  width: min(1192px, calc(100% - 64px));
  margin: 0 auto;
  padding: 44px 0 34px;
}

.page-heading {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 20px;
  margin-bottom: 42px;
}

.page-heading h1 {
  margin: 0;
  color: #080a0d;
  font-size: 28px;
}

.month-control {
  display: flex;
  align-items: center;
  gap: 4px;
  padding: 5px;
  border-radius: 9px;
  background: #f1f3f7;
}

.month-control button {
  width: 30px;
  height: 30px;
  border: 0;
  border-radius: 6px;
  color: #48566c;
  background: transparent;
  font-size: 23px;
  cursor: pointer;
}

.month-control label {
  position: relative;
  display: grid;
  min-width: 154px;
  height: 30px;
  place-items: center;
  color: #29364a;
  font-size: 14px;
}

.month-control input {
  position: absolute;
  inset: 0;
  width: 100%;
  opacity: 0;
  cursor: pointer;
}

.toolbar {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 24px;
  margin-bottom: 12px;
  padding: 0 8px;
}

.section-label {
  color: #69758b;
  font-size: 11px;
  font-weight: 700;
  text-transform: uppercase;
}

.legend {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.legend-pill {
  padding: 5px 12px;
  border-radius: 5px;
  font-size: 13px;
}

.pending {
  color: #fff;
  background: #fa5c36;
}

.confirmed {
  color: #2f74ff;
  background: #dce8ff;
}

.checked-in {
  color: #008c77;
  background: #b7fae8;
}

.checked-out {
  color: #444c5b;
  background: #cbd1db;
}

.timeline {
  overflow: auto;
  border: 1px solid #dfe4ec;
  border-radius: 7px;
  background: #fff;
}

.month-row,
.date-row,
.box-row {
  display: grid;
  min-width: 990px;
  grid-template-columns: 200px minmax(0, 1fr);
}

.month-row {
  min-height: 31px;
  border-bottom: 1px solid #e1e5eb;
  color: #6a7589;
  background: #f6f7fa;
  font-size: 10px;
  font-weight: 700;
  text-transform: uppercase;
}

.month-row div:last-child {
  padding: 9px 14px 6px;
  background: #f6f7fa;
}

.date-row {
  min-height: 46px;
  border-bottom: 1px solid #dfe4ec;
}

.box-heading {
  display: grid;
  align-content: center;
  padding: 0 20px;
  color: #6a7589;
  background: #f6f7fa;
  font-size: 13px;
}

.box-heading small,
.box-name small {
  margin-top: 6px;
  color: #738097;
  font-size: 11px;
}

.date-track,
.booking-track {
  display: grid;
  grid-template-columns: repeat(10, minmax(68px, 1fr));
}

.date-cell {
  display: grid;
  align-content: center;
  justify-items: center;
  gap: 3px;
  border-left: 1px solid #e1e5eb;
}

.date-cell strong {
  font-size: 15px;
  font-weight: 500;
}

.date-cell small {
  color: #6d7a90;
  font-size: 10px;
  text-transform: capitalize;
}

.weekend {
  background: #f2f4f8;
}

.today {
  background: transparent;
}

.box-row {
  min-height: 60px;
  border-bottom: 1px solid #dfe4ec;
}

.box-row:last-child {
  border-bottom: 0;
}

.box-name {
  display: flex;
  flex-direction: column;
  justify-content: center;
  padding: 0 20px;
  color: #29364a;
  font-size: 13px;
}

.booking-track {
  position: relative;
  min-height: 60px;
}

.date-column {
  min-height: 60px;
  border-left: 1px solid #e1e5eb;
}

.booking-bar {
  position: absolute;
  top: 4px;
  z-index: 2;
  display: flex;
  height: 52px;
  flex-direction: column;
  justify-content: center;
  gap: 3px;
  overflow: hidden;
  padding: 0 14px;
  border-radius: 6px;
  white-space: nowrap;
}

.booking-bar strong,
.booking-bar small {
  overflow: hidden;
  text-overflow: ellipsis;
}

.booking-bar strong {
  font-size: 14px;
}

.booking-bar small {
  font-size: 11px;
}

.timeline-booking--pending {
  color: #fff;
  background: #fa5c36;
}

.timeline-booking--confirmed {
  color: #2874ff;
  background: #dce8ff;
}

.timeline-booking--checked_in {
  color: #008b78;
  background: #b7fae8;
}

.timeline-booking--checked_out {
  color: #454d5b;
  background: #cbd1db;
}

.today-line {
  position: absolute;
  top: 0;
  bottom: 0;
  z-index: 3;
  width: 1px;
  background: #f25f3e;
  pointer-events: none;
}

.empty-state {
  display: grid;
  gap: 8px;
  min-width: 990px;
  min-height: 160px;
  place-items: center;
  color: #718096;
  font-size: 13px;
}

.empty-state a {
  color: #315fc9;
  font-size: 12px;
  text-decoration: none;
}

.error-message {
  margin: 0 0 14px;
  padding: 10px 12px;
  border-radius: 8px;
  color: #a9322e;
  background: #fff0ef;
  font-size: 13px;
}

.period-note {
  margin: 13px 0 0;
  color: #8591a3;
  font-size: 11px;
}

@media (max-width: 850px) {
  .timeline-page {
    width: calc(100% - 36px);
  }

  .toolbar {
    align-items: flex-start;
    flex-direction: column;
  }
}

@media (max-width: 600px) {
  .timeline-page {
    width: calc(100% - 26px);
    padding-top: 28px;
  }

  .page-heading {
    align-items: flex-start;
    margin-bottom: 26px;
  }

  .page-heading h1 {
    font-size: 22px;
  }

  .month-control label {
    min-width: 110px;
    font-size: 12px;
  }
}
</style>
