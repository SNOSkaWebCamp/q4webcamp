<script setup lang="ts">
import { computed, onMounted, ref } from "vue";
import { useRouter } from "vue-router";
import { getBookings, getPets, type BookingRecord, type PetRecord } from "../api/crm";
import { authSession, endSession } from "../api/session";

const router = useRouter();
const bookings = ref<BookingRecord[]>([]);
const pets = ref<PetRecord[]>([]);
const loading = ref(false);
const errorMessage = ref("");
const selectedStatus = ref("ALL");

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
        <label class="filter-field"><span>Статус</span>
          <select v-model="selectedStatus">
            <option value="ALL">Все статусы</option><option value="PENDING">Ожидает подтверждения</option>
            <option value="CONFIRMED">Подтверждено</option><option value="CHECKED_IN">На передержке</option>
            <option value="CHECKED_OUT">Завершено</option><option value="CANCELLED">Отменено</option>
          </select>
        </label>
      </div>

      <div class="list-toolbar"><span>{{ visibleBookings.length }} {{ visibleBookings.length === 1 ? "бронирование" : "бронирований" }}</span><button type="button" :disabled="loading" @click="loadBookings">{{ loading ? "Обновляем…" : "Обновить" }}</button></div>
      <p v-if="loading" class="state-card">Загружаем бронирования…</p>
      <div v-else-if="errorMessage" class="state-card error-state" role="alert"><span>{{ errorMessage }}</span><button type="button" @click="loadBookings">Повторить</button></div>
      <div v-else-if="bookings.length === 0" class="state-card empty-state"><span class="empty-icon" aria-hidden="true">▤</span><h2>Бронирований пока нет</h2><p>Когда вы отправите заявку на размещение, она появится здесь.</p></div>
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
.state-card { padding: 40px 20px; color: #748096; text-align: center; font-size: 13px; }
.error-state { display: flex; justify-content: center; align-items: center; gap: 12px; }
.error-state button { color: #a9322e; }
.empty-state h2 { margin: 12px 0 6px; color: #29364a; font-size: 17px; }
.empty-state p { margin: 0; }
.empty-icon { margin: 0 auto; border-radius: 50%; font-size: 20px; }
@media (max-width: 700px) { .owner-header { height: auto; min-height: 64px; padding: 10px 16px; flex-wrap: wrap; gap: 8px; } .owner-nav { order: 3; width: 100%; height: 38px; gap: 20px; } .owner-identity { margin-left: auto; gap: 10px; font-size: 12px; } .bookings-page { width: calc(100% - 28px); padding-top: 28px; } .page-heading { align-items: stretch; flex-direction: column; } h1 { font-size: 25px; } .filter-field select { width: 100%; } .booking-details,.owner-comment { margin-left: 0; } }
@media (max-width: 460px) { .booking-card { padding: 15px; } .booking-card__heading { align-items: flex-start; flex-direction: column; } .booking-details { gap: 16px; } }
</style>
