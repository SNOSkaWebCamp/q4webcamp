<script setup lang="ts">
import { onMounted, ref } from "vue";
import { useRoute } from "vue-router";
import AdminShell from "../components/AdminShell.vue";
import { getBooking, getBox, getDashboard, getPet, type BookingRecord, type BookingStatus, type BoxRecord, type DashboardGuest, type PetRecord } from "../api/crm";

const route = useRoute();
const booking = ref<BookingRecord | null>(null);
const pet = ref<PetRecord | null>(null);
const box = ref<BoxRecord | null>(null);
const ownerDetails = ref<DashboardGuest | null>(null);
const loading = ref(false);
const errorMessage = ref("");

async function loadBooking(): Promise<void> {
  const bookingId = Number(route.params.id);
  if (!Number.isInteger(bookingId) || bookingId < 1) {
    errorMessage.value = "Некорректный номер брони.";
    return;
  }

  loading.value = true;
  errorMessage.value = "";
  try {
    const loadedBooking = await getBooking(bookingId);
    booking.value = loadedBooking;
    pet.value = await getPet(loadedBooking.petId);
    box.value = loadedBooking.boxId === null ? null : await getBox(loadedBooking.boxId);

    if (["CONFIRMED", "CHECKED_IN", "CHECKED_OUT"].includes(loadedBooking.status)) {
      const ownerDate = loadedBooking.status === "CHECKED_OUT"
        ? loadedBooking.checkOutDate
        : loadedBooking.checkInDate;
      try {
        const dashboard = await getDashboard(ownerDate);
        ownerDetails.value = dashboard.guests.find((guest) => guest.bookingId === loadedBooking.id) ?? null;
      } catch {
        ownerDetails.value = null;
      }
    } else {
      ownerDetails.value = null;
    }
  } catch (error) {
    errorMessage.value = error instanceof Error ? error.message : "Не удалось загрузить бронь.";
  } finally {
    loading.value = false;
  }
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
  return new Intl.DateTimeFormat("ru-RU", { day: "2-digit", month: "long", year: "numeric" })
    .format(new Date(year, month - 1, day, 12));
}

onMounted(() => void loadBooking());
</script>

<template>
  <AdminShell>
    <main class="booking-detail-page">
      <RouterLink class="back-link" to="/admin/bookings">← Все заявки</RouterLink>

      <p v-if="loading" class="detail-state">Загружаем бронь…</p>
      <section v-else-if="errorMessage" class="detail-error" role="alert">
        <p>{{ errorMessage }}</p>
        <button type="button" @click="loadBooking">Повторить</button>
      </section>

      <template v-else-if="booking && pet">
        <header class="detail-heading">
          <div>
            <p class="eyebrow">Карточка брони</p>
            <h1>Бронь #{{ booking.id }}</h1>
          </div>
          <span :class="['booking-status', statusClass(booking.status)]">{{ statusLabel(booking.status) }}</span>
        </header>

        <article class="detail-card">
          <section class="detail-section detail-section--pet">
            <div class="pet-avatar" aria-hidden="true">{{ pet.name.slice(0, 1).toUpperCase() }}</div>
            <div>
              <span class="field-label">Питомец</span>
              <h2>{{ pet.name }}</h2>
              <p>{{ petTypeLabel(pet.type) }}<template v-if="pet.breed"> · {{ pet.breed }}</template></p>
            </div>
          </section>

          <div class="detail-grid">
            <section class="detail-section">
              <span class="field-label">Владелец</span>
              <strong>{{ ownerDetails?.ownerName || `Владелец #${pet.ownerId}` }}</strong>
              <a v-if="ownerDetails?.ownerPhone" :href="`tel:${ownerDetails.ownerPhone}`">{{ ownerDetails.ownerPhone }}</a>
              <small v-else>Контакт не возвращён API для этой брони</small>
            </section>
            <section class="detail-section">
              <span class="field-label">Даты проживания</span>
              <strong>{{ formatDate(booking.checkInDate) }} — {{ formatDate(booking.checkOutDate) }}</strong>
              <small>Дата выезда не включается в период проживания</small>
            </section>
            <section class="detail-section">
              <span class="field-label">Назначенный бокс</span>
              <strong>{{ box?.name || (booking.boxId === null ? "Не назначен" : `Бокс #${booking.boxId}`) }}</strong>
              <small v-if="box">{{ petTypeLabel(box.boxType) }} · размер {{ box.size }}<template v-if="!box.isActive"> · неактивен</template></small>
            </section>
            <section class="detail-section">
              <span class="field-label">Статус брони</span>
              <strong>{{ statusLabel(booking.status) }}</strong>
            </section>
          </div>

          <section class="comment-section">
            <span class="field-label">Пожелания владельца</span>
            <p>{{ booking.ownerComment || "Не заполнено." }}</p>
          </section>
          <p class="read-only-note">Карточка доступна только для просмотра.</p>
        </article>
      </template>
    </main>
  </AdminShell>
</template>

<style scoped>
.booking-detail-page { width: min(940px, calc(100% - 64px)); margin: 0 auto; padding: 38px 0 48px; color: #202a3a; font-family: Arial, Helvetica, sans-serif; }
.back-link { display: inline-block; margin-bottom: 24px; color: #315fc9; font-size: 13px; text-decoration: none; }
.back-link:hover { text-decoration: underline; }
.detail-heading { display: flex; justify-content: space-between; align-items: center; gap: 16px; margin-bottom: 20px; }
.eyebrow { margin: 0 0 6px; color: #748096; font-size: 11px; font-weight: 700; text-transform: uppercase; }
h1 { margin: 0; font-size: 28px; }
.booking-status { display: inline-block; padding: 7px 10px; border-radius: 6px; font-size: 12px; white-space: nowrap; }
.booking-status--pending { color: #946200; background: #fff4dc; }
.booking-status--confirmed { color: #315fc9; background: #edf3ff; }
.booking-status--checked-in { color: #16764d; background: #e8f5ee; }
.booking-status--checked-out { color: #5f6b7d; background: #eef1f5; }
.booking-status--cancelled { color: #a9322e; background: #fff0ef; }
.detail-card { overflow: hidden; border: 1px solid #dfe4ec; border-radius: 11px; background: #fff; }
.detail-section { display: grid; align-content: start; gap: 7px; min-width: 0; }
.detail-section--pet { display: flex; align-items: center; gap: 14px; padding: 22px; border-bottom: 1px solid #e8ebf0; }
.pet-avatar { display: grid; width: 52px; height: 52px; flex: 0 0 52px; place-items: center; border-radius: 12px; color: #29364a; background: #f0f3f8; font-size: 20px; font-weight: 700; }
.detail-section--pet h2 { margin: 0; font-size: 20px; }
.detail-section--pet p { margin: 0; color: #748096; font-size: 13px; }
.field-label { color: #748096; font-size: 10px; font-weight: 700; letter-spacing: 0.04em; text-transform: uppercase; }
.detail-grid { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 22px; padding: 24px 22px; }
.detail-section strong { color: #29364a; font-size: 14px; font-weight: 500; line-height: 1.5; }
.detail-section a { color: #315fc9; font-size: 12px; text-decoration: none; }
.detail-section small { color: #8792a4; font-size: 11px; line-height: 1.45; }
.comment-section { padding: 20px 22px; border-top: 1px solid #e8ebf0; }
.comment-section p { margin: 9px 0 0; padding: 13px; border-radius: 8px; color: #3d4a60; background: #f6f7fa; font-size: 13px; line-height: 1.6; white-space: pre-wrap; }
.read-only-note { margin: 0; padding: 13px 22px; border-top: 1px solid #e8ebf0; color: #748096; background: #fbfcfd; font-size: 11px; }
.detail-state { padding: 48px 16px; color: #748096; text-align: center; font-size: 13px; }
.detail-error { padding: 18px; border-radius: 9px; color: #a9322e; background: #fff0ef; font-size: 13px; }
.detail-error button { border: 0; padding: 0; color: inherit; background: transparent; font: inherit; text-decoration: underline; cursor: pointer; }
@media (max-width: 600px) { .booking-detail-page { width: calc(100% - 28px); padding-top: 28px; } h1 { font-size: 23px; } .detail-grid { grid-template-columns: 1fr; gap: 18px; padding: 20px 16px; } .detail-section--pet,.comment-section { padding-right: 16px; padding-left: 16px; } .read-only-note { padding-right: 16px; padding-left: 16px; } }
</style>
