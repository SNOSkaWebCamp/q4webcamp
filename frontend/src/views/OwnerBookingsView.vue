<script setup lang="ts">
import { computed, onMounted, ref, watch } from "vue";
import { useRoute, useRouter } from "vue-router";
import { createBooking, createPet, getBookings, getPets, updateBookingStatus, type BookingRecord, type BoxSize, type PetRecord, type PetType } from "../api/crm";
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
const newPetBirthDate = ref("");
const newPetType = ref<PetType | "">("");
const newPetBreed = ref("");
const preferredBoxSize = ref<BoxSize | "">("");
const showBoxSizeHelp = ref(false);
const checkInDate = ref("");
const checkOutDate = ref("");
const ownerComment = ref("");
const todayDate = new Date(Date.now() - new Date().getTimezoneOffset() * 60000).toISOString().slice(0, 10);
const cancelConfirmId = ref<number | null>(null);
const cancellingId = ref<number | null>(null);
const cancelError = ref("");
const cancelSuccess = ref("");

const petById = computed(() => new Map(pets.value.map((pet) => [pet.id, pet])));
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
  newPetBirthDate.value = "";
  newPetType.value = "";
  newPetBreed.value = "";
  preferredBoxSize.value = "";
  checkInDate.value = "";
  checkOutDate.value = "";
  ownerComment.value = "";
}

async function saveBooking(): Promise<void> {
  if ((!useExistingPet.value && (!newPetName.value.trim() || !newPetBirthDate.value || !newPetType.value)) ||
      (useExistingPet.value && !petId.value) || !preferredBoxSize.value || !checkInDate.value || !checkOutDate.value || creating.value) return;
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
        breed: newPetBreed.value.trim() || null,
        birthDate: newPetBirthDate.value,
        dietRestrictions: null,
        careInstructions: null,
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
      ownerComment: ownerComment.value.trim() || null,
      preferredBoxSize: preferredBoxSize.value as BoxSize,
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
  <div class="owner-app">
    <aside class="owner-sidebar">
      <RouterLink to="/owner/bookings" class="brand">ZooCRM</RouterLink>
      <nav class="owner-nav" aria-label="Разделы владельца">
        <RouterLink :to="{ name: 'owner-bookings', query: { new: '1' } }" :class="{ 'is-active': createOpen }">Новая заявка</RouterLink>
        <RouterLink to="/owner/bookings" :class="{ 'is-active': !reportsMode && !createOpen }">Мои заявки</RouterLink>
        <RouterLink :to="{ name: 'owner-bookings', query: { reports: '1' } }" :class="{ 'is-active': reportsMode }">Отчёты по питомцам</RouterLink>
      </nav>
      <div class="owner-identity"><span>{{ authSession.user?.fullName || "Владелец" }}</span><button type="button" @click="logout">Выйти</button></div>
    </aside>

    <main class="bookings-page">
      <div v-if="!createOpen" class="page-heading">
        <div><p class="eyebrow">Личный кабинет</p><h1>{{ reportsMode ? "Отчёты по питомцам" : "Мои заявки" }}</h1><p class="subtitle">{{ reportsMode ? "Дневники ухода по завершённым и текущим проживаниям." : "Заявки и поездки ваших питомцев." }}</p></div>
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

      <div v-if="createOpen" class="new-booking-heading">
        <RouterLink to="/owner/bookings">← Мои заявки</RouterLink>
        <h1>Новая заявка</h1>
      </div>
      <form v-if="createOpen" class="booking-form booking-form--page" @submit.prevent="saveBooking">
        <div class="form-heading"><h2>1. Дата проживания</h2><p>Выберите даты заезда и выезда.</p></div>
        <div class="form-grid">
          <label>Дата заезда<input v-model="checkInDate" type="date" :min="todayDate" required></label>
          <label>Дата выезда<input v-model="checkOutDate" type="date" :min="checkInDate || todayDate" required></label>
        </div>
        <div class="form-heading"><h2>2. О питомце</h2><p>Заполните данные питомца для заявки.</p></div>
        <button v-if="pets.length" type="button" class="existing-pet-toggle" @click="useExistingPet = !useExistingPet; petId = ''; createError = ''">
          {{ useExistingPet ? "Добавить нового питомца" : "Выбрать добавленного питомца" }}
        </button>
        <div v-if="useExistingPet" class="form-grid">
          <label class="wide-field">Питомец<select v-model="petId" required><option disabled value="">Выберите питомца</option><option v-for="pet in pets" :key="pet.id" :value="String(pet.id)">{{ pet.name }} · {{ pet.type === "DOG" ? "собака" : "кошка" }}<template v-if="pet.breed"> · {{ pet.breed }}</template></option></select></label>
        </div>
        <div v-else class="form-grid">
          <label>Кличка питомца<input v-model="newPetName" maxlength="50" required placeholder="Введите кличку"></label>
          <label>Дата рождения<input v-model="newPetBirthDate" type="date" :max="todayDate" required></label>
          <fieldset class="choice-field wide-field"><legend>Тип питомца</legend><div class="choice-buttons"><button type="button" :aria-pressed="newPetType === 'DOG'" @click="newPetType = 'DOG'">Собака</button><button type="button" :aria-pressed="newPetType === 'CAT'" @click="newPetType = 'CAT'">Кошка</button></div></fieldset>
          <label class="wide-field">Порода питомца<input v-model="newPetBreed" maxlength="50" placeholder="Введите породу"></label>
        </div>
        <div class="form-heading"><h2>3. Тип бокса</h2><p>Выберите желаемый размер бокса.</p></div>
        <fieldset class="choice-field"><legend>Размер бокса</legend><div class="choice-buttons choice-buttons--sizes"><button type="button" :aria-pressed="preferredBoxSize === 'S'" @click="preferredBoxSize = 'S'">S · Малый</button><button type="button" :aria-pressed="preferredBoxSize === 'M'" @click="preferredBoxSize = 'M'">M · Средний</button><button type="button" :aria-pressed="preferredBoxSize === 'L'" @click="preferredBoxSize = 'L'">L · Большой</button></div></fieldset>
        <button type="button" class="box-size-help" @click="showBoxSizeHelp = true">Посмотреть параметры бокса</button>
        <div class="form-heading"><h2>4. Комментарии</h2><p>Укажите пожелания и важные сведения для администратора.</p></div>
        <div class="form-grid">
          <label class="wide-field">Комментарий для администратора<textarea v-model="ownerComment" maxlength="2000" rows="3" placeholder="Пожелания и важная информация"></textarea><small>{{ ownerComment.length }}/2000</small></label>
        </div>
        <p v-if="createError" class="form-error" role="alert">{{ createError }}</p>
        <div class="form-actions"><button type="button" class="secondary-button" :disabled="creating" @click="closeCreateForm">Отмена</button><button type="submit" class="primary-button" :disabled="creating || !checkInDate || !checkOutDate || !preferredBoxSize || (useExistingPet ? !petId : !newPetName.trim() || !newPetBirthDate || !newPetType)">{{ creating ? "Отправляем…" : "Создать заявку" }}</button></div>
      </form>
      <p v-if="createSuccess" class="success-message" role="status">{{ createSuccess }}</p>
      <p v-if="cancelSuccess" class="success-message" role="status">{{ cancelSuccess }}</p>

      <template v-if="!createOpen">
      <div class="list-toolbar"><span>{{ visibleBookings.length }} {{ visibleBookings.length === 1 ? "заявка" : "заявок" }}</span><button type="button" :disabled="loading" @click="loadBookings">{{ loading ? "Обновляем…" : "Обновить" }}</button></div>
      <p v-if="loading" class="state-card">Загружаем бронирования…</p>
      <div v-else-if="errorMessage" class="state-card error-state" role="alert"><span>{{ errorMessage }}</span><button type="button" @click="loadBookings">Повторить</button></div>
      <div v-else-if="bookings.length === 0" class="state-card empty-state"><span class="empty-icon" aria-hidden="true">▤</span><h2>{{ reportsMode ? "Отчётов пока нет" : "Бронирований пока нет" }}</h2><p>{{ reportsMode ? "Завершённые и текущие проживания появятся здесь." : pets.length ? "Создайте первую заявку на размещение." : "Сначала добавьте питомца в разделе «Мои питомцы»." }}</p><RouterLink v-if="!reportsMode && !pets.length" to="/owner/pets">Перейти к питомцам</RouterLink></div>
      <div v-else-if="visibleBookings.length === 0" class="state-card">{{ reportsMode ? "Отчётов по питомцам пока нет." : "Бронирований с таким статусом нет." }}</div>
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
      </template>
    </main>
    <div v-if="showBoxSizeHelp" class="box-help-overlay" @click.self="showBoxSizeHelp = false">
      <section class="box-help-dialog" role="dialog" aria-modal="true" aria-labelledby="box-help-title">
        <button type="button" class="box-help-close" aria-label="Закрыть" @click="showBoxSizeHelp = false">×</button>
        <h2 id="box-help-title">Параметры боксов</h2>
        <p>Сравните размеры и выберите подходящий вариант для питомца.</p>
        <div class="box-help-table-wrap">
          <table class="box-help-table">
            <thead><tr><th>Размер</th><th>Габариты<br>(Д × Ш × В, см)</th><th>Для кого<br>(собаки)</th><th>Для кого<br>(кошки)</th></tr></thead>
            <tbody>
              <tr><th scope="row">S</th><td>60 × 45 × 45</td><td>до 5 кг<br>(чихуахуа, шпиц)</td><td>2–3 обычные кошки<br>или 1 крупная (мейн-кун)</td></tr>
              <tr><th scope="row">M</th><td>95 × 70 × 75</td><td>до 25 кг<br>(корги, бигль)</td><td>3–4 кошки или<br>2 крупных с запасом</td></tr>
              <tr><th scope="row">L</th><td>120 × 90 × 100</td><td>до 45 кг<br>(лабрадор, овчарка)</td><td>группа из 4–6 кошек<br>или 2–3 крупных + котята</td></tr>
            </tbody>
          </table>
        </div>
        <button type="button" class="box-help-done" @click="showBoxSizeHelp = false">Понятно</button>
      </section>
    </div>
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
@media (max-width: 700px) { .owner-app { grid-template-columns: 1fr; } .owner-sidebar { position: static; height: auto; gap: 14px; padding: 14px 16px; border-right: 0; border-bottom: 1px solid #e3e7ed; } .owner-nav { display: flex; flex-wrap: wrap; gap: 4px; margin-top: 0; } .owner-nav a { min-height: 34px; padding: 0 8px; font-size: 11px; } .owner-identity { display: flex; justify-content: space-between; align-items: center; margin-top: 0; padding-top: 10px; } .bookings-page { width: calc(100% - 28px); padding-top: 28px; } .page-heading { align-items: stretch; flex-direction: column; } h1 { font-size: 25px; } .heading-actions { align-items: stretch; flex-direction: column; } .filter-field select { width: 100%; } .form-grid { grid-template-columns: 1fr; } .wide-field { grid-column: auto; } .booking-details,.owner-comment,.booking-actions,.details-link,.report-link { margin-left: 0; } .booking-form--page { padding: 16px; } .box-help-overlay { padding: 12px; } .box-help-dialog { padding: 18px 14px; } }
@media (max-width: 460px) { .booking-card { padding: 15px; } .booking-card__heading { align-items: flex-start; flex-direction: column; } .booking-details { gap: 16px; } }
</style>
