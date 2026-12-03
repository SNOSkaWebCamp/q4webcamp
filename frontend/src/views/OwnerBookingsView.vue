<script setup lang="ts">
import { computed, onMounted, ref, watch } from "vue";
import { useRoute, useRouter } from "vue-router";
import { createBooking, createPet, getBookings, getPets, updateBookingStatus, type BookingRecord, type PetRecord, type PetType } from "../api/crm";
import { authSession, endSession } from "../api/session";

const router = useRouter();
const route = useRoute();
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
const useExistingPet = ref(false);
const createdPetId = ref<number | null>(null);
const newPetName = ref("");
const newPetType = ref<PetType | "">("");
const newPetBreed = ref("");
const newPetAge = ref("");
const newPetCareInstructions = ref("");
const consentAccepted = ref(false);
const checkInDate = ref("");
const checkOutDate = ref("");
const todayDate = new Date(Date.now() - new Date().getTimezoneOffset() * 60000).toISOString().slice(0, 10);
const cancelConfirmId = ref<number | null>(null);
const cancellingId = ref<number | null>(null);
const cancelError = ref("");
const cancelSuccess = ref("");

const petById = computed(() => new Map(pets.value.map((pet) => [pet.id, pet])));
const selectedPet = computed(() => (useExistingPet.value && petId.value ? petById.value.get(Number(petId.value)) ?? null : null));
const stayNights = computed(() => {
  if (!checkInDate.value || !checkOutDate.value) return 0;
  return Math.max(0, Math.round((Date.parse(checkOutDate.value) - Date.parse(checkInDate.value)) / 86_400_000));
});
const summaryPetName = computed(() => selectedPet.value?.name || newPetName.value.trim() || "Не выбран");
const summaryPetType = computed(() => selectedPet.value?.type || newPetType.value);
const summaryPetTypeLabel = computed(() => summaryPetType.value === "DOG" ? "собака" : summaryPetType.value === "CAT" ? "кошка" : "вид не выбран");
const reportsMode = computed(() => route.query.reports === "1");
const visibleBookings = computed(() => {
  const source = reportsMode.value
    ? bookings.value.filter((booking) => booking.status === "CHECKED_IN" || booking.status === "CHECKED_OUT")
    : bookings.value;
  const filtered = selectedStatus.value === "ALL"
    ? source
    : source.filter((booking) => booking.status === selectedStatus.value);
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
  useExistingPet.value = false;
  createdPetId.value = null;
  newPetName.value = "";
  newPetType.value = "";
  newPetBreed.value = "";
  newPetAge.value = "";
  newPetCareInstructions.value = "";
  consentAccepted.value = false;
  checkInDate.value = "";
  checkOutDate.value = "";
}

function birthDateFromAge(ageValue: string | number | null): string | undefined {
  if (ageValue === null || String(ageValue).trim() === "") return undefined;
  const ageYears = Number(ageValue);
  if (!Number.isInteger(ageYears) || ageYears < 0 || ageYears > 40) return undefined;
  const birthday = new Date();
  birthday.setFullYear(birthday.getFullYear() - ageYears);
  const localDate = new Date(birthday.getTime() - birthday.getTimezoneOffset() * 60_000);
  return localDate.toISOString().slice(0, 10);
}

function formatSummaryDate(value: string): string {
  if (!value) return "—";
  const [year, month, day] = value.split("-").map(Number);
  return new Intl.DateTimeFormat("ru-RU", { day: "numeric", month: "long" }).format(new Date(year, month - 1, day));
}

function formatSummaryMonth(value: string): string {
  if (!value) return "";
  const [year, month, day] = value.split("-").map(Number);
  return new Intl.DateTimeFormat("ru-RU", { month: "long", year: "numeric" }).format(new Date(year, month - 1, day));
}

async function saveBooking(): Promise<void> {
  if ((!useExistingPet.value && (!newPetName.value.trim() || !newPetType.value || !newPetBreed.value.trim())) ||
      (useExistingPet.value && !petId.value) || !checkInDate.value || !checkOutDate.value || !consentAccepted.value || creating.value) return;
  if (checkOutDate.value <= checkInDate.value) {
    createError.value = "Дата выезда должна быть позже даты заезда.";
    return;
  }
  creating.value = true;
  createError.value = "";
  createSuccess.value = "";
  try {
    let resolvedPetId = useExistingPet.value ? Number(petId.value) : createdPetId.value;
    if (!useExistingPet.value && resolvedPetId === null) {
      const pet = await createPet({
        name: newPetName.value.trim(),
        type: newPetType.value as PetType,
        breed: newPetBreed.value.trim(),
        birthDate: birthDateFromAge(newPetAge.value),
        dietRestrictions: null,
        careInstructions: newPetCareInstructions.value.trim() || null,
        feedingTimes: [],
      });
      resolvedPetId = pet.id;
      createdPetId.value = pet.id;
      pets.value = [...pets.value, pet];
    }
    const created = await createBooking({
      petId: resolvedPetId!,
      checkInDate: checkInDate.value,
      checkOutDate: checkOutDate.value,
      ownerComment: null,
    });
    bookings.value = [created, ...bookings.value];
    selectedStatus.value = "ALL";
    createSuccess.value = "Заявка отправлена. Она появится в списке со статусом «Ожидает подтверждения».";
    closeCreateForm();
  } catch (error) {
    const message = error instanceof Error ? error.message : "Не удалось отправить заявку на бронирование.";
    createError.value = createdPetId.value !== null && !useExistingPet.value
      ? `Данные питомца сохранены, но заявку создать не удалось: ${message}. Повторите отправку, питомец не будет создан повторно.`
      : message;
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

function shortStatusLabel(status: BookingRecord["status"]): string {
  const labels: Record<BookingRecord["status"], string> = {
    PENDING: "Новая",
    CONFIRMED: "Подтверждена",
    CHECKED_IN: "Заселено",
    CHECKED_OUT: "Выселено",
    CANCELLED: "Отменена",
  };
  return labels[status];
}

function formatShortDateRange(start: string, end: string): string {
  const parseDate = (value: string) => {
    const [year, month, day] = value.split("-").map(Number);
    return new Date(year, month - 1, day);
  };
  const startDate = parseDate(start);
  const endDate = parseDate(end);
  const startDay = new Intl.DateTimeFormat("ru-RU", { day: "2-digit" }).format(startDate);
  const endLabel = new Intl.DateTimeFormat("ru-RU", { day: "2-digit", month: "short", year: "numeric" }).format(endDate);
  if (startDate.getMonth() === endDate.getMonth() && startDate.getFullYear() === endDate.getFullYear()) {
    const monthYear = new Intl.DateTimeFormat("ru-RU", { month: "short", year: "numeric" }).format(endDate);
    return `${startDay} — ${endDate.getDate()} ${monthYear}`;
  }
  const startLabel = new Intl.DateTimeFormat("ru-RU", { day: "2-digit", month: "short", year: "numeric" }).format(startDate);
  return `${startLabel} — ${endLabel}`;
}

function formatDate(value: string): string {
  const [year, month, day] = value.split("-").map(Number);
  return new Intl.DateTimeFormat("ru-RU", { day: "numeric", month: "long", year: "numeric" }).format(new Date(year, month - 1, day));
}

onMounted(() => void loadBookings());
watch(() => route.query.new, (value) => {
  if (value === "1") {
    createOpen.value = true;
    void router.replace({ name: "owner-bookings" });
  }
}, { immediate: true });
watch(() => route.query.reports, (value) => {
  if (value === "1") createOpen.value = false;
});
</script>

<template>
  <div :class="['owner-app', { 'owner-app--create': createOpen }]">
    <header v-if="createOpen" class="create-topbar">
      <RouterLink to="/owner/bookings" class="create-brand">Передержка</RouterLink>
      <nav aria-label="Навигация владельца">
        <RouterLink to="/owner/bookings">Мои заявки</RouterLink>
        <RouterLink to="/owner/pets">Мои питомцы</RouterLink>
        <a href="#support">Помощь</a>
      </nav>
      <div class="user-menu create-user" tabindex="0" role="group" aria-label="Меню аккаунта">
        <span class="user-menu__name">{{ authSession.user?.fullName || "Владелец" }}</span>
        <button type="button" class="user-menu__logout" @click="logout">Выйти</button>
      </div>
    </header>
    <header v-else class="list-topbar">
      <RouterLink to="/owner/bookings" class="list-brand">Логотип</RouterLink>
      <div class="user-menu" tabindex="0" role="group" aria-label="Меню аккаунта">
        <span class="user-menu__name">{{ authSession.user?.fullName || "Владелец" }}</span>
        <button type="button" class="user-menu__logout" @click="logout">Выйти</button>
      </div>
    </header>
    <aside v-if="!createOpen" class="owner-sidebar">
      <RouterLink to="/owner/bookings" class="brand">ZooCRM</RouterLink>
      <nav class="owner-nav" aria-label="Разделы владельца">
        <span class="nav-caption">РАЗДЕЛЫ</span>
        <RouterLink :to="{ name: 'owner-bookings', query: { new: '1' } }"><span aria-hidden="true">＋</span> Новая заявка</RouterLink>
        <RouterLink to="/owner/bookings" :class="{ 'is-active': !reportsMode && !createOpen }"><span aria-hidden="true">▤</span> Мои заявки</RouterLink>
        <RouterLink :to="{ name: 'owner-bookings', query: { reports: '1' } }" :class="{ 'is-active': reportsMode }"><span aria-hidden="true">☑</span> Отчёты по питомцу</RouterLink>
      </nav>
      <div class="owner-identity"><span>{{ authSession.user?.fullName || "Владелец" }}</span><button type="button" @click="logout">Выйти</button></div>
    </aside>

    <main class="bookings-page">
      <div v-if="!createOpen" class="page-heading">
        <div><h1>{{ reportsMode ? "Отчёты по питомцам" : "Мои заявки" }}</h1></div>
        <div class="heading-actions">
          <button type="button" class="primary-button create-booking-button" @click="createOpen = !createOpen; createError = ''">
            <span aria-hidden="true">⊕</span> Создать заявку
          </button>
        </div>
      </div>

      <section v-if="createOpen" class="create-content">
        <div class="create-breadcrumb"><RouterLink to="/owner/bookings">Личный кабинет</RouterLink><span>/</span><RouterLink to="/owner/bookings">Мои заявки</RouterLink><span>/</span><span>Новая заявка</span></div>
        <div class="create-title"><h1>Создать заявку</h1><p>Забронируйте место и расскажите, как позаботиться о вашем питомце.</p></div>
        <div class="create-columns">
          <form class="booking-form booking-form--page" @submit.prevent="saveBooking">
            <section class="create-section">
              <div class="form-heading"><h2>1. Даты проживания</h2></div>
              <div class="form-grid">
                <label>Дата заезда *<input v-model="checkInDate" type="date" :min="todayDate" required></label>
                <label>Дата выезда *<input v-model="checkOutDate" type="date" :min="checkInDate || todayDate" required></label>
              </div>
              <p v-if="stayNights > 0" class="stay-hint">{{ stayNights }} {{ stayNights === 1 ? "ночь" : stayNights < 5 ? "ночи" : "ночей" }} · Заезд с 10:00, выезд до 18:00</p>
            </section>
            <section class="create-section">
              <div class="form-heading"><h2>2. О питомце</h2></div>
              <button v-if="pets.length" type="button" class="existing-pet-toggle" @click="useExistingPet = !useExistingPet; petId = ''; createError = ''">{{ useExistingPet ? "Добавить нового питомца" : "Выбрать добавленного питомца" }}</button>
              <div v-if="useExistingPet" class="form-grid">
                <label class="wide-field">Питомец *<select v-model="petId" required><option disabled value="">Выберите питомца</option><option v-for="pet in pets" :key="pet.id" :value="String(pet.id)">{{ pet.name }} · {{ pet.type === "DOG" ? "собака" : "кошка" }}<template v-if="pet.breed"> · {{ pet.breed }}</template></option></select></label>
                <label class="wide-field">Особенности ухода<textarea v-model="newPetCareInstructions" maxlength="2000" rows="3" placeholder="Расскажите о привычках и особенностях питомца"></textarea></label>
              </div>
              <div v-else class="form-grid">
                <label>Кличка питомца *<input v-model="newPetName" maxlength="50" required placeholder="Введите кличку"></label>
                <label>Вид питомца *<select v-model="newPetType" required><option disabled value="">Выберите вид</option><option value="DOG">Собака</option><option value="CAT">Кошка</option></select></label>
                <label>Порода *<input v-model="newPetBreed" maxlength="50" required placeholder="Введите породу"></label>
                <label>Возраст<input v-model="newPetAge" type="number" min="0" max="40" step="1" placeholder="Например, 3 года"></label>
                <label class="wide-field">Особенности ухода<textarea v-model="newPetCareInstructions" maxlength="2000" rows="3" placeholder="Расскажите о привычках и особенностях питомца"></textarea></label>
              </div>
            </section>
            <label class="consent-field"><input v-model="consentAccepted" type="checkbox" required><span>Согласен с правилами проживания и обработкой персональных данных</span></label>
            <p v-if="createError" class="form-error" role="alert">{{ createError }}</p>
            <div class="form-actions"><span class="required-note">* Обязательные поля</span><button type="submit" class="primary-button" :disabled="creating || !checkInDate || !checkOutDate || !consentAccepted || (useExistingPet ? !petId : !newPetName.trim() || !newPetType || !newPetBreed.trim())">{{ creating ? "Отправляем…" : "Отправить" }}</button></div>
          </form>
          <aside class="create-summary">
            <section class="summary-card booking-summary-card">
              <h2>Ваше бронирование</h2><span class="summary-caption">Питомец</span>
              <p class="summary-pet">{{ summaryPetName }}<template v-if="summaryPetType"> · {{ summaryPetTypeLabel }}</template></p>
              <div class="summary-dates"><div><span class="summary-caption">Заезд</span><strong>{{ formatSummaryDate(checkInDate) }}</strong></div><div><span class="summary-caption">Выезд</span><strong>{{ formatSummaryDate(checkOutDate) }}</strong></div></div>
              <div class="summary-nights"><strong>{{ stayNights }} {{ stayNights === 1 ? "ночь" : stayNights < 5 ? "ночи" : "ночей" }}</strong><span>{{ formatSummaryMonth(checkInDate) }}</span></div>
            </section>
            <section class="summary-card next-steps"><h2>Что будет дальше</h2>
              <div class="next-step"><span>01</span><p><strong>Проверим свободные места</strong><small>Администратор подтвердит заявку.</small></p></div>
              <div class="next-step"><span>02</span><p><strong>Пришлём подтверждение</strong><small>Статус появится в ваших заявках.</small></p></div>
              <div class="next-step"><span>03</span><p><strong>Будем ждать на заезд</strong><small>Возьмите ветпаспорт и привычный корм.</small></p></div>
            </section>
          </aside>
        </div>
        <footer id="support" class="create-footer"><span>Нужна помощь с бронированием? Напишите администратору</span><span>Ответим ежедневно с 09:00 до 21:00</span></footer>
      </section>
      <p v-if="createSuccess" class="success-message" role="status">{{ createSuccess }}</p>
      <p v-if="cancelSuccess" class="success-message" role="status">{{ cancelSuccess }}</p>

      <template v-if="!createOpen">
      <div class="list-toolbar"><span>{{ visibleBookings.length }} {{ visibleBookings.length === 1 ? "заявка" : "заявок" }}</span></div>
      <p v-if="loading" class="state-card">Загружаем бронирования…</p>
      <div v-else-if="errorMessage" class="state-card error-state" role="alert"><span>{{ errorMessage }}</span><button type="button" @click="loadBookings">Повторить</button></div>
      <div v-else-if="bookings.length === 0" class="state-card empty-state"><span class="empty-icon" aria-hidden="true">▤</span><h2>{{ reportsMode ? "Отчётов пока нет" : "Заявок пока нет" }}</h2><p>{{ reportsMode ? "Завершённые и текущие проживания появятся здесь." : "Создайте первую заявку на размещение." }}</p></div>
      <div v-else-if="visibleBookings.length === 0" class="state-card">{{ reportsMode ? "Отчётов по питомцам пока нет." : "Бронирований с таким статусом нет." }}</div>
      <section v-else class="booking-list" aria-label="Список бронирований">
        <RouterLink v-for="booking in visibleBookings" :key="booking.id" class="booking-card" :to="{ name: 'owner-booking-detail', params: { id: booking.id } }">
          <div class="booking-card__body">
            <div class="booking-card__summary">
              <h2>{{ petById.get(booking.petId)?.name || `Питомец #${booking.petId}` }}</h2>
              <p>{{ petById.get(booking.petId)?.type === "DOG" ? "Собака" : "Кошка" }}<template v-if="petById.get(booking.petId)?.breed"> · {{ petById.get(booking.petId)?.breed }}</template><template v-if="booking.boxId"> · Бокс {{ String(booking.boxId).padStart(2, "0") }}</template><template v-if="booking.preferredBoxSize"> · {{ booking.preferredBoxSize }} — {{ booking.preferredBoxSize === "S" ? "Малый" : booking.preferredBoxSize === "M" ? "Средний" : "Большой" }}</template><template v-else-if="!booking.boxId"> · Бокс —</template> · Бронь №{{ booking.id }}</p>
              <time>{{ formatShortDateRange(booking.checkInDate, booking.checkOutDate) }}</time>
            </div>
            <div class="booking-card__actions">
              <span :class="['status-badge', `status-badge--${booking.status.toLowerCase()}`]">{{ shortStatusLabel(booking.status) }}</span>
            </div>
          </div>
        </RouterLink>
      </section>
      </template>
    </main>
  </div>
</template>

<style scoped>
.owner-app { display: grid; grid-template-columns: 232px minmax(0, 1fr); min-height: 100vh; color: #202a3a; background: #f7f8fb; font-family: Arial, Helvetica, sans-serif; }
.owner-sidebar { position: sticky; top: 0; display: flex; height: 100vh; flex-direction: column; padding: 26px 18px 20px; border-right: 1px solid #e3e7ed; background: #fff; }
.brand { color: #202a3a; font-size: 20px; font-weight: 700; text-decoration: none; }
.owner-nav { display: grid; gap: 6px; margin-top: 40px; }
.owner-nav a { display: flex; min-height: 42px; align-items: center; padding: 0 12px; border-radius: 6px; color: #536078; font-size: 13px; text-decoration: none; }
.owner-nav a:hover,.owner-nav a.is-active { color: #202a3a; background: #edf2fb; font-weight: 700; }
.owner-identity { display: grid; gap: 8px; margin-top: auto; padding-top: 18px; border-top: 1px solid #edf0f4; color: #485368; font-size: 12px; }.bookings-page { width: min(1120px, calc(100% - 48px)); margin: 0 auto; padding: 42px 0 56px; }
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
.new-booking-heading { width: min(820px, 100%); margin: 10px auto 16px; }
.new-booking-heading a { color: #536078; font-size: 12px; }
.new-booking-heading h1 { margin-top: 18px; font-size: 25px; }
.booking-form--page { width: min(820px, 100%); gap: 12px; margin: 0 auto 30px; padding: 20px 24px; border-radius: 6px; }
.booking-form--page .form-heading { margin-top: 6px; }
.booking-form--page .form-heading h2 { font-size: 14px; }
.existing-pet-toggle { justify-self: start; border: 0; padding: 2px 0; color: #315fc9; background: transparent; font: inherit; font-size: 12px; text-decoration: underline; cursor: pointer; }
.choice-field { min-width: 0; margin: 0; padding: 0; border: 0; }
.choice-field legend { margin-bottom: 7px; color: #69758b; font-size: 11px; font-weight: 700; }
.choice-buttons { display: flex; flex-wrap: wrap; gap: 8px; }
.choice-buttons button { min-height: 40px; padding: 0 16px; border: 1px solid #dfe4ec; border-radius: 6px; color: #536078; background: #fff; font: inherit; font-size: 12px; cursor: pointer; }
.choice-buttons button[aria-pressed="true"] { border-color: #315fc9; color: #315fc9; background: #edf3ff; font-weight: 700; }
.box-size-help { justify-self: start; border: 0; padding: 0; color: #315fc9; background: transparent; font: inherit; font-size: 11px; text-decoration: underline; cursor: pointer; }
.box-help-overlay { position: fixed; inset: 0; z-index: 20; display: grid; place-items: center; padding: 24px; background: rgb(25 30 39 / 72%); }
.box-help-dialog { position: relative; width: min(860px, 100%); padding: 24px; border-radius: 8px; color: #202a3a; background: #fff; box-shadow: 0 18px 48px rgb(0 0 0 / 24%); }
.box-help-dialog h2 { margin: 0 32px 5px 0; font-size: 20px; }
.box-help-dialog > p { margin: 0 0 18px; color: #748096; font-size: 12px; }
.box-help-close { position: absolute; top: 12px; right: 14px; border: 0; padding: 2px 6px; color: #657187; background: transparent; font: inherit; font-size: 21px; cursor: pointer; }
.box-help-table-wrap { overflow-x: auto; }
.box-help-table { width: 100%; min-width: 620px; border-collapse: collapse; text-align: left; }
.box-help-table th,.box-help-table td { padding: 12px 10px; border: 1px solid #e1e5eb; color: #364257; font-size: 12px; font-weight: 400; line-height: 1.4; vertical-align: top; }
.box-help-table thead th { color: #536078; background: #f6f7fa; font-size: 11px; font-weight: 700; }
.box-help-table tbody th { width: 56px; color: #29364a; font-weight: 700; }
.box-help-done { display: block; min-width: 112px; min-height: 38px; margin: 16px 0 0 auto; border: 0; border-radius: 5px; color: #fff; background: #202a3a; font: inherit; font-size: 12px; cursor: pointer; }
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
/* Creation page follows the two-column Figma booking layout. */
.owner-app--create { display: block; min-height: 100vh; background: #fff; }
.create-topbar { display: grid; grid-template-columns: 1fr auto 1fr; align-items: center; min-height: 68px; padding: 0 max(28px, calc((100% - 1200px) / 2)); border-bottom: 1px solid #e6e9ef; }
.create-brand { color: #29364a; font-size: 16px; font-weight: 700; text-decoration: none; }
.create-topbar nav { display: flex; gap: 28px; }
.create-topbar nav a,.create-user { color: #68758a; font-size: 12px; text-decoration: none; }
.create-topbar nav a:hover { color: #29364a; }
.create-user { justify-self: end; color: #29364a; }
.user-menu { position: relative; z-index: 5; display: inline-flex; flex-direction: column; align-items: flex-end; outline: none; }
.user-menu__name { display: block; color: #303b4e; font-size: 11px; font-weight: 600; cursor: default; }
.create-user .user-menu__name { color: #29364a; font-size: 12px; }
.user-menu__logout { position: absolute; top: 100%; right: 0; min-width: 112px; min-height: 34px; margin: 0; padding: 0 12px; border: 1px solid #e1e6ed; border-radius: 0 0 6px 6px; color: #364257; background: #fff; box-shadow: 0 5px 12px rgb(26 39 58 / 12%); font: inherit; font-size: 12px; text-align: left; cursor: pointer; visibility: hidden; opacity: 0; transform: translateY(-3px); transition: opacity .12s ease, transform .12s ease, visibility .12s; }
.user-menu:hover .user-menu__logout,.user-menu:focus .user-menu__logout,.user-menu:focus-within .user-menu__logout { visibility: visible; opacity: 1; transform: translateY(0); }
.user-menu__logout:hover,.user-menu__logout:focus-visible { color: #a9322e; background: #fff6f5; }
.user-menu:focus-visible .user-menu__name { outline: 2px solid #8eace8; outline-offset: 3px; border-radius: 2px; }
.create-content { width: min(1200px, calc(100% - 56px)); margin: 0 auto; padding: 22px 0 24px; }
.create-breadcrumb { display: flex; gap: 8px; color: #8a94a5; font-size: 10px; }
.create-breadcrumb a { color: inherit; text-decoration: none; }
.create-title { margin: 13px 0 16px; }
.create-title h1 { font-size: 24px; }
.create-title p { margin: 6px 0 0; color: #748096; font-size: 12px; }
.create-columns { display: grid; grid-template-columns: minmax(0, 1.8fr) minmax(260px, .9fr); align-items: start; gap: 18px; }
.booking-form--page { width: auto; gap: 0; margin: 0; padding: 14px; border-color: #e3e8f0; border-radius: 8px; }
.create-section { padding: 0 0 13px; }
.create-section + .create-section { padding-top: 12px; border-top: 1px solid #edf0f4; }
.booking-form--page .form-heading { margin: 0 0 9px; }
.booking-form--page .form-heading h2 { color: #364257; font-size: 14px; }
.booking-form--page .form-grid { gap: 11px 14px; }
.booking-form--page .form-grid label { gap: 5px; }
.booking-form--page .form-grid input,.booking-form--page .form-grid select,.booking-form--page .form-grid textarea { border-color: #e0e5ed; border-radius: 6px; background: #f7f8fb; font-size: 12px; }
.booking-form--page .form-grid input,.booking-form--page .form-grid select { height: 36px; }
.booking-form--page .form-grid textarea { min-height: 54px; }
.stay-hint { margin: 7px 0 0; color: #818c9f; font-size: 10px; }
.existing-pet-toggle { margin: -2px 0 9px; font-size: 11px; }
.consent-field { display: flex; align-items: flex-start; gap: 7px; padding: 11px 0; border-top: 1px solid #edf0f4; color: #68758a; font-size: 10px; line-height: 1.4; }
.consent-field input { width: 14px; height: 14px; margin: 0; accent-color: #29364a; }
.form-actions { align-items: center; padding-top: 9px; border-top: 1px solid #edf0f4; }
.required-note { margin-right: auto; color: #8792a4; font-size: 10px; }
.booking-form--page .primary-button { min-width: 124px; min-height: 34px; padding: 7px 14px; font-size: 11px; }
.create-summary { display: grid; gap: 14px; }
.summary-card { padding: 17px 16px; border: 1px solid #e3e8f0; border-radius: 8px; background: #fff; }
.booking-summary-card { background: #f7f8fb; }
.summary-card h2 { margin: 0 0 14px; color: #364257; font-size: 14px; }
.summary-caption { display: block; color: #8a94a5; font-size: 10px; }
.summary-pet { margin: 4px 0 10px; padding-bottom: 9px; border-bottom: 1px solid #e5e8ee; color: #364257; font-size: 12px; }
.summary-dates { display: grid; grid-template-columns: 1fr 1fr; gap: 10px; }
.summary-dates strong { display: block; margin-top: 4px; color: #364257; font-size: 11px; font-weight: 400; }
.summary-nights { display: grid; gap: 3px; margin-top: 12px; padding: 10px; border-radius: 6px; background: #fff; }
.summary-nights strong { color: #364257; font-size: 11px; }
.summary-nights span { color: #8a94a5; font-size: 9px; }
.next-steps { padding-bottom: 12px; }
.next-steps h2 { margin-bottom: 12px; }
.next-step { display: grid; grid-template-columns: 20px 1fr; gap: 8px; margin-top: 12px; }
.next-step > span { color: #657187; font-size: 9px; }
.next-step p { display: grid; gap: 3px; margin: 0; }
.next-step strong { color: #536078; font-size: 10px; }
.next-step small { color: #8a94a5; font-size: 9px; line-height: 1.4; }
.create-footer { display: flex; justify-content: space-between; gap: 20px; margin-top: 20px; color: #8a94a5; font-size: 9px; }
/* Requests list layout from the Figma screen. */
.owner-app:not(.owner-app--create) { display: grid; grid-template-columns: 220px minmax(0, 1fr); grid-template-rows: 68px minmax(0, 1fr); min-height: 100vh; background: #fff; }
.list-topbar { grid-column: 1 / -1; grid-row: 1; display: flex; align-items: center; justify-content: space-between; padding: 0 max(28px, calc((100% - 1120px) / 2)); border-bottom: 1px solid #e8ebf0; background: #fff; }
.list-brand { color: #202a3a; font-size: 16px; font-weight: 700; text-decoration: none; }
.list-topbar > span { color: #303b4e; font-size: 11px; font-weight: 600; }
.owner-app:not(.owner-app--create) .owner-sidebar { grid-column: 1; grid-row: 2; position: relative; top: auto; height: auto; min-height: 0; margin: 20px 20px 28px 28px; padding: 15px 14px; border: 1px solid #e3e8f0; border-radius: 8px; }
.owner-app:not(.owner-app--create) .owner-sidebar .brand,.owner-app:not(.owner-app--create) .owner-identity { display: none; }
.owner-app:not(.owner-app--create) .owner-nav { gap: 5px; margin-top: 0; }
.nav-caption { padding: 3px 6px 6px; color: #8792a4; font-size: 9px; }
.owner-app:not(.owner-app--create) .owner-nav a { min-height: 34px; gap: 7px; padding: 0 8px; border: 1px solid transparent; border-radius: 5px; font-size: 10px; }
.owner-app:not(.owner-app--create) .owner-nav a span { width: 14px; color: #4c596c; font-size: 13px; }
.owner-app:not(.owner-app--create) .owner-nav a.is-active { border-color: #9ab4eb; color: #3a66bd; background: #edf3ff; }
.owner-app:not(.owner-app--create) .owner-nav a.is-active span { color: #3a66bd; }
.owner-app:not(.owner-app--create) .bookings-page { grid-column: 2; grid-row: 2; width: min(920px, calc(100% - 60px)); margin: 0 0 0 40px; padding: 26px 0 48px; }
.owner-app:not(.owner-app--create) .page-heading { align-items: center; margin-bottom: 12px; }
.owner-app:not(.owner-app--create) .page-heading h1 { font-size: 18px; }
.owner-app:not(.owner-app--create) .heading-actions { align-items: center; }
.create-booking-button { display: inline-flex; min-height: 32px; align-items: center; gap: 7px; padding: 0 12px; border-radius: 5px; font-size: 10px; }
.create-booking-button span { font-size: 15px; line-height: 1; }
.owner-app:not(.owner-app--create) .list-toolbar { justify-content: flex-start; margin: 0; padding: 0 12px 8px; font-size: 10px; }
.owner-app:not(.owner-app--create) .booking-list { min-height: 460px; align-content: start; gap: 12px; padding: 14px 10px; border: 1px solid #e3e8f0; border-radius: 8px; background: #fff; }
.owner-app:not(.owner-app--create) .booking-card { display: block; padding: 13px 15px; border-color: #e3e8f0; border-left: 2px solid #cfd6e1; border-radius: 6px; box-shadow: none; color: inherit; text-decoration: none; transition: border-color .15s, box-shadow .15s; }
.owner-app:not(.owner-app--create) .booking-card:hover { border-color: #b7c5df; box-shadow: 0 2px 8px rgb(34 48 69 / 6%); }
.owner-app:not(.owner-app--create) .booking-card:has(.status-badge--pending) { border-left-color: #ff7758; }
.owner-app:not(.owner-app--create) .booking-card:has(.status-badge--checked_in) { border-left-color: #9debd9; }
.owner-app:not(.owner-app--create) .booking-card__body { display: flex; justify-content: space-between; align-items: center; gap: 16px; }
.booking-card__summary { min-width: 0; }
.booking-card__summary h2 { margin: 0 0 5px; color: #364257; font-size: 13px; }
.booking-card__summary p { overflow: hidden; margin: 0 0 7px; color: #8792a4; font-size: 10px; text-overflow: ellipsis; white-space: nowrap; }
.booking-card__summary time { color: #536078; font-size: 10px; }
.booking-card__actions { display: grid; justify-items: end; gap: 5px; flex: 0 0 auto; }
.owner-app:not(.owner-app--create) .status-badge { padding: 4px 8px; border-radius: 4px; font-size: 9px; }
.owner-app:not(.owner-app--create) .status-badge--pending { color: #fff; background: #f65e37; }
.owner-app:not(.owner-app--create) .status-badge--checked_in { color: #198873; background: #a9f3e3; }
.owner-app:not(.owner-app--create) .status-badge--checked_out,.owner-app:not(.owner-app--create) .status-badge--cancelled { color: #536078; background: #c9d0dc; }
.owner-app:not(.owner-app--create) .state-card { min-height: 460px; display: grid; align-content: center; justify-items: center; gap: 9px; border-radius: 8px; }
.owner-app:not(.owner-app--create) .empty-icon { margin: 0; }
.owner-app:not(.owner-app--create) .empty-state h2 { margin: 2px 0; font-size: 16px; }
.owner-app:not(.owner-app--create) .empty-state p { max-width: 420px; }
.owner-app:not(.owner-app--create) .success-message { margin-bottom: 10px; font-size: 11px; }
/* Responsive requests page: wider working area with balanced outer margins. */
.owner-app:not(.owner-app--create) { grid-template-columns: clamp(24px, 5vw, 96px) clamp(210px, 17vw, 260px) clamp(32px, 5vw, 80px) minmax(0, 1fr) clamp(24px, 5vw, 96px); grid-template-rows: 68px minmax(0, 1fr); }
.owner-app:not(.owner-app--create) .list-topbar { min-height: 68px; padding: 0 clamp(24px, 5vw, 96px); }
.owner-app:not(.owner-app--create) .owner-sidebar { grid-column: 2; grid-row: 2; width: auto; height: auto; min-height: 520px; margin: 20px 0 28px; padding: 20px 18px; }
.owner-app:not(.owner-app--create) .bookings-page { grid-column: 4; grid-row: 2; width: 100%; max-width: none; margin: 0; padding: 26px 0 48px; }
.owner-app:not(.owner-app--create) .page-heading { min-height: 42px; margin: 0 0 14px; }
.owner-app:not(.owner-app--create) .page-heading h1 { font-size: 24px; }
.owner-app:not(.owner-app--create) .list-toolbar { padding: 0 14px 10px; font-size: 12px; }
.owner-app:not(.owner-app--create) .booking-list { min-height: 483px; gap: 15px; padding: 15px 12px; }
.owner-app:not(.owner-app--create) .booking-card { min-height: 92px; padding: 14px 15px; }
.owner-app:not(.owner-app--create) .booking-card__body { align-items: stretch; }
.owner-app:not(.owner-app--create) .booking-card__summary h2 { font-size: 16px; }
.owner-app:not(.owner-app--create) .booking-card__summary p,.owner-app:not(.owner-app--create) .booking-card__summary time { font-size: 12px; }
.owner-app:not(.owner-app--create) .booking-card__summary p { margin-bottom: 7px; }
.owner-app:not(.owner-app--create) .booking-card__actions { min-width: 84px; align-self: end; margin-bottom: 0; }
.owner-app:not(.owner-app--create) .status-badge { padding: 6px 12px; font-size: 11px; }
.owner-app:not(.owner-app--create) .owner-nav { gap: 8px; }
.owner-app:not(.owner-app--create) .owner-nav a { min-height: 44px; padding: 0 12px; font-size: 13px; }
.owner-app:not(.owner-app--create) .nav-caption { padding: 4px 10px 8px; font-size: 10px; }
.create-booking-button { min-height: 42px; padding: 0 16px; font-size: 12px; }
@media (max-width: 850px) {
  .owner-app:not(.owner-app--create) { grid-template-columns: minmax(16px, 1fr); grid-template-rows: 60px auto 1fr; }
  .owner-app:not(.owner-app--create) .list-topbar { grid-column: 1; grid-row: 1; min-height: 60px; padding: 0 18px; }
  .owner-app:not(.owner-app--create) .owner-sidebar { grid-column: 1; grid-row: 2; width: auto; height: auto; min-height: 0; margin: 12px 16px 0; }
  .owner-app:not(.owner-app--create) .bookings-page { grid-column: 1; grid-row: 3; width: calc(100% - 32px); margin: 0 auto; padding: 20px 0 32px; }
  .owner-app:not(.owner-app--create) .booking-list { min-height: 360px; }
}
@media (max-width: 760px) {
  .create-topbar { grid-template-columns: 1fr auto; gap: 8px; padding: 12px 18px; }
  .create-topbar nav { grid-column: 1 / -1; grid-row: 2; justify-content: space-between; gap: 12px; }
  .create-user { grid-column: 2; grid-row: 1; }
  .create-content { width: calc(100% - 32px); padding-top: 18px; }
  .create-columns { grid-template-columns: 1fr; }
  .create-summary { grid-template-columns: repeat(2, minmax(0, 1fr)); }
}
@media (max-width: 520px) {
  .create-summary { grid-template-columns: 1fr; }
  .create-footer { flex-direction: column; gap: 8px; }
  .booking-form--page .form-grid { grid-template-columns: 1fr; }
  .booking-form--page .wide-field { grid-column: auto; }
}
@media (max-width: 700px) {
  .owner-app:not(.owner-app--create) { grid-template-columns: 1fr; grid-template-rows: auto auto 1fr; }
  .owner-app:not(.owner-app--create) .list-topbar { grid-column: 1; grid-row: 1; min-height: 56px; padding: 0 16px; }
  .owner-app:not(.owner-app--create) .owner-sidebar { grid-column: 1; grid-row: 2; margin: 10px 14px 0; padding: 10px; }
  .owner-app:not(.owner-app--create) .owner-nav { display: flex; flex-wrap: wrap; }
  .owner-app:not(.owner-app--create) .owner-nav .nav-caption { flex-basis: 100%; }
  .owner-app:not(.owner-app--create) .bookings-page { grid-column: 1; grid-row: 3; width: calc(100% - 28px); margin: 0 auto; padding: 20px 0 32px; }
  .owner-app:not(.owner-app--create) .page-heading { align-items: flex-start; }
  .owner-app:not(.owner-app--create) .state-card { min-height: 320px; }
}
@media (max-width: 700px) { .owner-app { grid-template-columns: 1fr; } .owner-sidebar { position: static; height: auto; gap: 14px; padding: 14px 16px; border-right: 0; border-bottom: 1px solid #e3e7ed; } .owner-nav { display: flex; flex-wrap: wrap; gap: 4px; margin-top: 0; } .owner-nav a { min-height: 34px; padding: 0 8px; font-size: 11px; } .owner-identity { display: flex; justify-content: space-between; align-items: center; margin-top: 0; padding-top: 10px; } .bookings-page { width: calc(100% - 28px); padding-top: 28px; } .page-heading { align-items: stretch; flex-direction: column; } h1 { font-size: 25px; } .heading-actions { align-items: stretch; flex-direction: column; } .filter-field select { width: 100%; } .form-grid { grid-template-columns: 1fr; } .wide-field { grid-column: auto; } .booking-details,.owner-comment,.booking-actions,.details-link,.report-link { margin-left: 0; } .booking-form--page { padding: 16px; } .box-help-overlay { padding: 12px; } .box-help-dialog { padding: 18px 14px; } }
@media (max-width: 460px) { .booking-card { padding: 15px; } .booking-card__heading { align-items: flex-start; flex-direction: column; } .booking-details { gap: 16px; } }
</style>
