<script setup lang="ts">
import { onMounted, ref, watch } from "vue";
import { useRoute, useRouter } from "vue-router";
import { getBooking, getPet, type BookingRecord, type PetRecord } from "../api/crm";
import { authSession, endSession } from "../api/session";

const route = useRoute();
const router = useRouter();
const booking = ref<BookingRecord | null>(null);
const pet = ref<PetRecord | null>(null);
const loading = ref(false);
const errorMessage = ref("");

async function loadDetails(): Promise<void> {
  const id = Number(route.params.id);
  if (!Number.isInteger(id) || id < 1) {
    errorMessage.value = "Некорректный номер бронирования.";
    booking.value = null;
    pet.value = null;
    return;
  }
  loading.value = true;
  errorMessage.value = "";
  try {
    const loadedBooking = await getBooking(id);
    const loadedPet = await getPet(loadedBooking.petId);
    booking.value = loadedBooking;
    pet.value = loadedPet;
  } catch (error) {
    errorMessage.value = error instanceof Error ? error.message : "Не удалось загрузить бронирование.";
    booking.value = null;
    pet.value = null;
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
    PENDING: "Ожидает подтверждения", CONFIRMED: "Подтверждено", CHECKED_IN: "Питомец на передержке",
    CHECKED_OUT: "Завершено", CANCELLED: "Отменено",
  };
  return labels[status];
}

function formatDate(value: string): string {
  const [year, month, day] = value.split("-").map(Number);
  return new Intl.DateTimeFormat("ru-RU", { day: "numeric", month: "long", year: "numeric" }).format(new Date(year, month - 1, day));
}

onMounted(() => void loadDetails());
watch(() => route.params.id, () => void loadDetails());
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

    <main class="detail-page">
      <RouterLink class="back-link" to="/owner/bookings">← Все бронирования</RouterLink>
      <p v-if="loading" class="state-card">Загружаем данные заявки…</p>
      <div v-else-if="errorMessage" class="state-card error-state" role="alert"><span>{{ errorMessage }}</span><button type="button" @click="loadDetails">Повторить</button></div>
      <template v-else-if="booking && pet">
        <div class="detail-heading"><div><p class="eyebrow">Заявка #{{ booking.id }}</p><h1>Бронирование</h1></div><span :class="['status-badge', `status-badge--${booking.status.toLowerCase()}`]">{{ statusLabel(booking.status) }}</span></div>
        <section class="detail-card" aria-labelledby="stay-heading">
          <h2 id="stay-heading">Период проживания</h2>
          <dl class="stay-grid"><div><dt>Заезд</dt><dd>{{ formatDate(booking.checkInDate) }}</dd></div><div><dt>Выезд</dt><dd>{{ formatDate(booking.checkOutDate) }}</dd></div></dl>
          <div v-if="booking.ownerComment" class="comment-block"><h3>Комментарий к заявке</h3><p>{{ booking.ownerComment }}</p></div>
        </section>
        <section class="detail-card" aria-labelledby="pet-heading">
          <h2 id="pet-heading">Питомец</h2>
          <div class="pet-title"><span class="pet-avatar" aria-hidden="true">{{ pet.type === "DOG" ? "П" : "К" }}</span><div><h3>{{ pet.name }}</h3><p>{{ pet.type === "DOG" ? "Собака" : "Кошка" }}<template v-if="pet.breed"> · {{ pet.breed }}</template></p></div></div>
          <dl class="pet-details">
            <div v-if="pet.feedingTimes.length"><dt>Время кормления</dt><dd>{{ pet.feedingTimes.join(", ") }}</dd></div>
            <div v-if="pet.dietRestrictions"><dt>Особенности питания</dt><dd>{{ pet.dietRestrictions }}</dd></div>
            <div v-if="pet.careInstructions"><dt>Инструкции по уходу</dt><dd>{{ pet.careInstructions }}</dd></div>
          </dl>
        </section>
      </template>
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
.owner-identity button,.error-state button { border: 0; padding: 7px 0; color: #315fc9; background: transparent; font: inherit; cursor: pointer; }
.detail-page { width: min(860px, calc(100% - 48px)); margin: 0 auto; padding: 32px 0 56px; }
.back-link { color: #315fc9; font-size: 12px; text-decoration: none; }
.back-link:hover { text-decoration: underline; }
.detail-heading { display: flex; justify-content: space-between; align-items: center; gap: 16px; margin: 24px 0 18px; }
.eyebrow { margin: 0 0 7px; color: #748096; font-size: 11px; font-weight: 700; text-transform: uppercase; }
h1 { margin: 0; color: #202a3a; font-size: 28px; }
.status-badge { padding: 7px 10px; border-radius: 6px; font-size: 11px; white-space: nowrap; }
.status-badge--pending { color: #98650b; background: #fff4d8; }.status-badge--confirmed { color: #315fc9; background: #edf3ff; }
.status-badge--checked_in { color: #16764d; background: #e8f5ee; }.status-badge--checked_out,.status-badge--cancelled { color: #657187; background: #eef1f5; }
.detail-card,.state-card { margin-bottom: 14px; padding: 20px; border: 1px solid #e1e5eb; border-radius: 10px; background: #fff; }
.detail-card h2 { margin: 0 0 16px; color: #29364a; font-size: 16px; }
.stay-grid { display: flex; flex-wrap: wrap; gap: 42px; margin: 0; }
.stay-grid div,.pet-details div { display: grid; gap: 5px; }
dt { color: #8792a4; font-size: 10px; text-transform: uppercase; }dd { margin: 0; color: #364257; font-size: 13px; line-height: 1.5; }
.comment-block { margin-top: 18px; padding-top: 14px; border-top: 1px solid #edf0f4; }
.comment-block h3 { margin: 0 0 6px; color: #748096; font-size: 11px; font-weight: 600; }
.comment-block p { margin: 0; color: #364257; font-size: 13px; line-height: 1.5; white-space: pre-wrap; }
.pet-title { display: flex; align-items: center; gap: 12px; margin-bottom: 16px; }
.pet-avatar { display: grid; width: 44px; height: 44px; place-items: center; border-radius: 11px; color: #315fc9; background: #edf3ff; font-size: 16px; font-weight: 700; }
.pet-title h3 { margin: 0 0 4px; color: #29364a; font-size: 16px; }.pet-title p { margin: 0; color: #748096; font-size: 12px; }
.pet-details { display: grid; gap: 14px; margin: 0; }
.state-card { padding: 40px 20px; color: #748096; text-align: center; font-size: 13px; }.error-state { display: flex; justify-content: center; align-items: center; gap: 12px; }
@media (max-width: 700px) { .owner-header { height: auto; min-height: 64px; padding: 10px 16px; flex-wrap: wrap; gap: 8px; }.owner-nav { order: 3; width: 100%; height: 38px; gap: 20px; }.owner-identity { margin-left: auto; gap: 10px; font-size: 12px; }.detail-page { width: calc(100% - 28px); padding-top: 24px; } }
@media (max-width: 460px) { .detail-heading { align-items: flex-start; flex-direction: column; }h1 { font-size: 24px; }.detail-card { padding: 16px; }.stay-grid { gap: 24px; } }
</style>
