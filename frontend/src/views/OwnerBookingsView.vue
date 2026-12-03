<script setup lang="ts">
import { computed, onMounted, ref } from "vue";
import { useRouter } from "vue-router";
import { createBooking, getBookings, getPets, updateBookingStatus, type BookingRecord, type PetRecord } from "../api/crm";
import { authSession, endSession } from "../api/session";

const router = useRouter();
const bookings = ref<BookingRecord[]>([]);
const pets = ref<PetRecord[]>([]);
const loading = ref(false);
const errorMessage = ref("");
const selectedStatus = ref("ALL");
const createOpen = ref(false);
const creating = ref(false);
const createError = ref("");
const createSuccess = ref("");
const petId = ref("");
const checkInDate = ref("");
const checkOutDate = ref("");
const ownerComment = ref("");
const todayDate = new Date(Date.now() - new Date().getTimezoneOffset() * 60000).toISOString().slice(0, 10);
const cancelConfirmId = ref<number | null>(null);
const cancellingId = ref<number | null>(null);
const cancelError = ref("");
const cancelSuccess = ref("");

const petById = computed(() => new Map(pets.value.map((pet) => [pet.id, pet])));
const visibleBookings = computed(() => {
  const filtered = selectedStatus.value === "ALL"
    ? bookings.value
    : bookings.value.filter((booking) => booking.status === selectedStatus.value);
  return [...filtered].sort((a, b) => b.checkInDate.localeCompare(a.checkInDate));
});

async function loadBookings(): Promise<void> {
  loading.value = true;
  errorMessage.value = "";
  try {
    const [bookingData, petData] = await Promise.all([getBookings(), getPets()]);
    bookings.value = bookingData;
    pets.value = petData;
  } catch (error) {
    errorMessage.value = error instanceof Error ? error.message : "Не удалось загрузить бронирования.";
  } finally {
    loading.value = false;
  }
}

function closeCreateForm(): void {
  createOpen.value = false;
  createError.value = "";
  petId.value = "";
  checkInDate.value = "";
  checkOutDate.value = "";
  ownerComment.value = "";
}

async function saveBooking(): Promise<void> {
  if (!petId.value || !checkInDate.value || !checkOutDate.value || creating.value) return;
  if (checkOutDate.value <= checkInDate.value) {
    createError.value = "Дата выезда должна быть позже даты заезда.";
    return;
  }
  creating.value = true;
  createError.value = "";
  createSuccess.value = "";
  try {
    const created = await createBooking({
      petId: Number(petId.value),
      checkInDate: checkInDate.value,
      checkOutDate: checkOutDate.value,
      ownerComment: ownerComment.value.trim() || null,
    });
    bookings.value = [created, ...bookings.value];
    selectedStatus.value = "ALL";
    createSuccess.value = "Заявка отправлена. Она появится в списке со статусом «Ожидает подтверждения».";
    closeCreateForm();
  } catch (error) {
    createError.value = error instanceof Error ? error.message : "Не удалось отправить заявку на бронирование.";
  } finally {
    creating.value = false;
  }
}

async function cancelBooking(id: number): Promise<void> {
  if (cancellingId.value !== null) return;
  cancellingId.value = id;
  cancelError.value = "";
  cancelSuccess.value = "";
  try {
    const updated = await updateBookingStatus(id, "CANCELLED");
    bookings.value = bookings.value.map((booking) => booking.id === id ? updated : booking);
    cancelConfirmId.value = null;
    cancelSuccess.value = `Заявка #${id} отменена.`;
  } catch (error) {
    const message = error instanceof Error ? error.message : "Не удалось отменить заявку.";
    cancelError.value = /INVALID_STATUS_TRANSITION|BOOKING_STATUS_CHANGED/i.test(message)
      ? "Статус заявки уже изменился. Обновите список и попробуйте снова."
      : message;
  } finally {
    cancellingId.value = null;
  }
}

function logout(): void {
  endSession();
  void router.replace("/login");
}

function statusLabel(status: BookingRecord["status"]): string {
  const labels: Record<BookingRecord["status"], string> = {
    PENDING: "Ожидает подтверждения",
    CONFIRMED: "Подтверждено",
    CHECKED_IN: "Питомец на передержке",
    CHECKED_OUT: "Завершено",
    CANCELLED: "Отменено",
  };
  return labels[status];
}

function formatDate(value: string): string {
  const [year, month, day] = value.split("-").map(Number);
  return new Intl.DateTimeFormat("ru-RU", { day: "numeric", month: "long", year: "numeric" }).format(new Date(year, month - 1, day));
}

onMounted(() => void loadBookings());
</script>

<template>
  <div class="owner-app">
    <header class="owner-header">
      <RouterLink to="/owner/pets" class="brand">ZooCRM</RouterLink>
      <nav class="owner-nav" aria-label="Разделы владельца">
        <RouterLink to="/owner/pets" active-class="is-active">Мои питомцы</RouterLink>
        <RouterLink to="/owner/bookings" active-class="is-active">Мои бронирования</RouterLink>
      </nav>
      <div class="owner-identity"><span>{{ authSession.user?.fullName || "Владелец" }}</span><button type="button" @click="logout">Выйти</button></div>
    </header>

    <main class="bookings-page">
      <div class="page-heading">
        <div><p class="eyebrow">Личный кабинет</p><h1>Мои бронирования</h1><p class="subtitle">Заявки и поездки ваших питомцев.</p></div>
        <div class="heading-actions">
          <label class="filter-field"><span>Статус</span>
            <select v-model="selectedStatus">
              <option value="ALL">Все статусы</option><option value="PENDING">Ожидает подтверждения</option>
              <option value="CONFIRMED">Подтверждено</option><option value="CHECKED_IN">На передержке</option>
              <option value="CHECKED_OUT">Завершено</option><option value="CANCELLED">Отменено</option>
            </select>
          </label>
          <button type="button" class="primary-button" :disabled="pets.length === 0" @click="createOpen = !createOpen; createError = ''">
            {{ createOpen ? "Закрыть форму" : "Новая заявка" }}
          </button>
        </div>
      </div>

      <form v-if="createOpen" class="booking-form" @submit.prevent="saveBooking">
        <div class="form-heading"><h2>Заявка на размещение</h2><p>Выберите питомца и даты проживания. После отправки заявка получит статус «Ожидает подтверждения».</p></div>
        <div class="form-grid">
          <label class="wide-field">Питомец<select v-model="petId" required><option disabled value="">Выберите питомца</option><option v-for="pet in pets" :key="pet.id" :value="String(pet.id)">{{ pet.name }} · {{ pet.type === "DOG" ? "собака" : "кошка" }}</option></select></label>
          <label>Дата заезда<input v-model="checkInDate" type="date" :min="todayDate" required></label>
          <label>Дата выезда<input v-model="checkOutDate" type="date" :min="checkInDate || todayDate" required></label>
          <label class="wide-field">Комментарий для администратора<textarea v-model="ownerComment" maxlength="2000" rows="3" placeholder="Пожелания и важная информация"></textarea><small>{{ ownerComment.length }}/2000</small></label>
        </div>
        <p v-if="createError" class="form-error" role="alert">{{ createError }}</p>
        <div class="form-actions"><button type="button" class="secondary-button" :disabled="creating" @click="closeCreateForm">Отмена</button><button type="submit" class="primary-button" :disabled="creating || !petId || !checkInDate || !checkOutDate">{{ creating ? "Отправляем…" : "Отправить заявку" }}</button></div>
      </form>
      <p v-if="createSuccess" class="success-message" role="status">{{ createSuccess }}</p>
      <p v-if="cancelSuccess" class="success-message" role="status">{{ cancelSuccess }}</p>

      <div class="list-toolbar"><span>{{ visibleBookings.length }} {{ visibleBookings.length === 1 ? "бронирование" : "бронирований" }}</span><button type="button" :disabled="loading" @click="loadBookings">{{ loading ? "Обновляем…" : "Обновить" }}</button></div>
      <p v-if="loading" class="state-card">Загружаем бронирования…</p>
      <div v-else-if="errorMessage" class="state-card error-state" role="alert"><span>{{ errorMessage }}</span><button type="button" @click="loadBookings">Повторить</button></div>
      <div v-else-if="bookings.length === 0" class="state-card empty-state"><span class="empty-icon" aria-hidden="true">▤</span><h2>Бронирований пока нет</h2><p>{{ pets.length ? "Создайте первую заявку на размещение." : "Сначала добавьте питомца в разделе «Мои питомцы»." }}</p><RouterLink v-if="!pets.length" to="/owner/pets">Перейти к питомцам</RouterLink></div>
      <div v-else-if="visibleBookings.length === 0" class="state-card">Бронирований с таким статусом нет.</div>
      <section v-else class="booking-list" aria-label="Список бронирований">
        <article v-for="booking in visibleBookings" :key="booking.id" class="booking-card">
          <div class="booking-card__heading">
            <div class="pet-heading"><span class="pet-avatar" aria-hidden="true">{{ petById.get(booking.petId)?.type === "DOG" ? "П" : "К" }}</span><div><h2>{{ petById.get(booking.petId)?.name || `Питомец #${booking.petId}` }}</h2><span>{{ petById.get(booking.petId)?.type === "DOG" ? "Собака" : "Кошка" }}</span></div></div>
            <span :class="['status-badge', `status-badge--${booking.status.toLowerCase()}`]">{{ statusLabel(booking.status) }}</span>
          </div>
          <dl class="booking-details">
            <div><dt>Заезд</dt><dd>{{ formatDate(booking.checkInDate) }}</dd></div>
            <div><dt>Выезд</dt><dd>{{ formatDate(booking.checkOutDate) }}</dd></div>
            <div><dt>Номер заявки</dt><dd>#{{ booking.id }}</dd></div>
          </dl>
          <p v-if="booking.ownerComment" class="owner-comment"><strong>Комментарий:</strong> {{ booking.ownerComment }}</p>
          <RouterLink class="details-link" :to="{ name: 'owner-booking-detail', params: { id: booking.id } }">Подробнее о заявке</RouterLink>
          <RouterLink v-if="booking.status === 'CHECKED_IN' || booking.status === 'CHECKED_OUT'" class="report-link" :to="{ name: 'owner-care-report', params: { id: booking.id } }">Дневник ухода</RouterLink>
          <div v-if="booking.status === 'PENDING'" class="booking-actions">
            <template v-if="cancelConfirmId !== booking.id">
              <button type="button" class="cancel-link" :disabled="cancellingId !== null" @click="cancelConfirmId = booking.id; cancelError = ''">Отменить заявку</button>
            </template>
            <div v-else class="cancel-confirm" role="group" :aria-label="`Подтверждение отмены заявки ${booking.id}`">
              <span>Отменить эту заявку?</span>
              <button type="button" class="confirm-cancel" :disabled="cancellingId === booking.id" @click="cancelBooking(booking.id)">{{ cancellingId === booking.id ? "Отменяем…" : "Да, отменить" }}</button>
              <button type="button" class="keep-booking" :disabled="cancellingId === booking.id" @click="cancelConfirmId = null; cancelError = ''">Оставить</button>
            </div>
            <p v-if="cancelConfirmId === booking.id && cancelError" class="cancel-error" role="alert">{{ cancelError }}</p>
          </div>
        </article>
      </section>
    </main>
  </div>
</template>

<style scoped>
.owner-app { min-height: 100vh; color: #202a3a; background: #f7f8fb; font-family: Arial, Helvetica, sans-serif; }
.owner-header { display: flex; height: 72px; justify-content: space-between; align-items: center; padding: 0 max(24px, calc((100% - 1120px) / 2)); border-bottom: 1px solid #e3e7ed; background: #fff; }
.brand { color: #202a3a; font-size: 20px; font-weight: 700; text-decoration: none; }
.owner-nav { display: flex; align-self: stretch; gap: 24px; }
.owner-nav a { display: flex; align-items: center; border-bottom: 2px solid transparent; color: #657187; font-size: 13px; text-decoration: none; }
.owner-nav a.is-active { border-color: #202a3a; color: #202a3a; font-weight: 700; }
.owner-identity { display: flex; align-items: center; gap: 18px; color: #485368; font-size: 13px; }
.owner-identity button,.list-toolbar button,.error-state button { border: 0; padding: 7px 0; color: #315fc9; background: transparent; font: inherit; cursor: pointer; }
.bookings-page { width: min(1120px, calc(100% - 48px)); margin: 0 auto; padding: 42px 0 56px; }
.page-heading { display: flex; justify-content: space-between; align-items: end; gap: 20px; margin-bottom: 20px; }
.eyebrow { margin: 0 0 7px; color: #748096; font-size: 11px; font-weight: 700; text-transform: uppercase; }
h1 { margin: 0; color: #202a3a; font-size: 29px; }
.subtitle { margin: 8px 0 0; color: #748096; font-size: 14px; }
.filter-field { display: grid; gap: 6px; color: #69758b; font-size: 11px; font-weight: 700; }
.filter-field select { min-width: 210px; height: 40px; padding: 0 10px; border: 1px solid #dfe4ec; border-radius: 7px; color: #29364a; background: #fff; font: inherit; font-size: 12px; }
.heading-actions { display: flex; align-items: end; gap: 9px; }
.primary-button,.secondary-button { min-height: 40px; padding: 9px 13px; border: 0; border-radius: 7px; color: #fff; background: #202a3a; font: inherit; font-size: 12px; cursor: pointer; }
.secondary-button { border: 1px solid #dfe4ec; color: #39465b; background: #fff; }
.primary-button:disabled,.secondary-button:disabled { cursor: not-allowed; opacity: .55; }
.booking-form { display: grid; gap: 14px; margin-bottom: 18px; padding: 18px; border: 1px solid #dfe4ec; border-radius: 10px; background: #fff; }
.form-heading h2 { margin: 0; color: #29364a; font-size: 17px; }
.form-heading p { margin: 5px 0 0; color: #748096; font-size: 12px; line-height: 1.5; }
.form-grid { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 12px; }
.form-grid label { display: grid; gap: 6px; color: #69758b; font-size: 11px; font-weight: 700; }
.form-grid input,.form-grid select,.form-grid textarea { width: 100%; min-width: 0; padding: 9px 10px; border: 1px solid #dfe4ec; border-radius: 6px; color: #29364a; background: #fff; font: inherit; font-size: 13px; }
.form-grid input,.form-grid select { height: 40px; }
.form-grid textarea { resize: vertical; line-height: 1.45; }
.form-grid small { color: #8792a4; font-size: 10px; font-weight: 400; text-align: right; }
.wide-field { grid-column: 1 / -1; }
.form-error { margin: 0; color: #a9322e; font-size: 12px; }
.success-message { margin: 0 0 14px; padding: 11px 13px; border-radius: 8px; color: #16764d; background: #e8f5ee; font-size: 13px; }
.form-actions { display: flex; justify-content: flex-end; gap: 9px; }
.empty-state a { display: inline-block; margin-top: 12px; color: #315fc9; }
.list-toolbar { display: flex; justify-content: space-between; align-items: center; margin-bottom: 12px; color: #748096; font-size: 12px; }
.list-toolbar button:disabled { opacity: .6; cursor: wait; }
.booking-list { display: grid; gap: 12px; }
.booking-card,.state-card { padding: 18px 20px; border: 1px solid #e1e5eb; border-radius: 10px; background: #fff; }
.booking-card__heading { display: flex; justify-content: space-between; align-items: center; gap: 16px; }
.pet-heading { display: flex; align-items: center; gap: 12px; min-width: 0; }
.pet-avatar,.empty-icon { display: grid; flex: 0 0 auto; width: 42px; height: 42px; place-items: center; border-radius: 11px; color: #315fc9; background: #edf3ff; font-size: 16px; font-weight: 700; }
.pet-heading h2 { overflow-wrap: anywhere; margin: 0 0 4px; color: #29364a; font-size: 16px; }
.pet-heading div > span { color: #748096; font-size: 11px; }
.status-badge { padding: 6px 9px; border-radius: 6px; font-size: 10px; white-space: nowrap; }
.status-badge--pending { color: #98650b; background: #fff4d8; }
.status-badge--confirmed { color: #315fc9; background: #edf3ff; }
.status-badge--checked_in { color: #16764d; background: #e8f5ee; }
.status-badge--checked_out,.status-badge--cancelled { color: #657187; background: #eef1f5; }
.booking-details { display: flex; flex-wrap: wrap; gap: 30px; margin: 17px 0 0 54px; }
.booking-details div { display: grid; gap: 4px; }
.booking-details dt { color: #8792a4; font-size: 10px; text-transform: uppercase; }
.booking-details dd { margin: 0; color: #364257; font-size: 12px; }
.owner-comment { margin: 14px 0 0 54px; color: #657187; font-size: 12px; line-height: 1.5; }
.owner-comment strong { color: #39465b; }
.booking-actions { margin: 14px 0 0 54px; }
.details-link { display: inline-block; margin: 14px 0 0 54px; color: #315fc9; font-size: 12px; text-decoration: none; }
.details-link:hover { text-decoration: underline; }
.report-link { display: inline-block; margin: 14px 0 0 14px; color: #315fc9; font-size: 12px; text-decoration: none; }
.report-link:hover { text-decoration: underline; }
.cancel-link,.keep-booking { border: 0; padding: 4px 0; color: #657187; background: transparent; font: inherit; font-size: 12px; text-decoration: underline; cursor: pointer; }
.cancel-link:disabled { opacity: .5; cursor: not-allowed; }
.cancel-confirm { display: flex; flex-wrap: wrap; align-items: center; gap: 12px; color: #657187; font-size: 12px; }
.confirm-cancel { border: 0; padding: 5px 8px; border-radius: 5px; color: #fff; background: #a9322e; font: inherit; font-size: 11px; cursor: pointer; }
.confirm-cancel:disabled,.keep-booking:disabled { opacity: .5; cursor: wait; }
.keep-booking { color: #315fc9; }
.cancel-error { margin: 8px 0 0; color: #a9322e; font-size: 11px; }
.state-card { padding: 40px 20px; color: #748096; text-align: center; font-size: 13px; }
.error-state { display: flex; justify-content: center; align-items: center; gap: 12px; }
.error-state button { color: #a9322e; }
.empty-state h2 { margin: 12px 0 6px; color: #29364a; font-size: 17px; }
.empty-state p { margin: 0; }
.empty-icon { margin: 0 auto; border-radius: 50%; font-size: 20px; }
@media (max-width: 700px) { .owner-header { height: auto; min-height: 64px; padding: 10px 16px; flex-wrap: wrap; gap: 8px; } .owner-nav { order: 3; width: 100%; height: 38px; gap: 20px; } .owner-identity { margin-left: auto; gap: 10px; font-size: 12px; } .bookings-page { width: calc(100% - 28px); padding-top: 28px; } .page-heading { align-items: stretch; flex-direction: column; } h1 { font-size: 25px; } .heading-actions { align-items: stretch; flex-direction: column; } .filter-field select { width: 100%; } .form-grid { grid-template-columns: 1fr; } .wide-field { grid-column: auto; } .booking-details,.owner-comment,.booking-actions,.details-link,.report-link { margin-left: 0; } }
@media (max-width: 460px) { .booking-card { padding: 15px; } .booking-card__heading { align-items: flex-start; flex-direction: column; } .booking-details { gap: 16px; } }
</style>
