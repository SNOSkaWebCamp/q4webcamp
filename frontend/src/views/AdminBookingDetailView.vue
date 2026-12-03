<script setup lang="ts">
import { computed, ref, watch } from "vue";
import { useRoute } from "vue-router";
import AdminShell from "../components/AdminShell.vue";
import { getBooking, getBox, getDashboard, getPet, getTimeline, updateBookingStatus, type BookingRecord, type BookingStatus, type BoxRecord, type DashboardGuest, type PetRecord, type TimelineBox } from "../api/crm";

const route = useRoute();
const booking = ref<BookingRecord | null>(null);
const pet = ref<PetRecord | null>(null);
const box = ref<BoxRecord | null>(null);
const ownerDetails = ref<DashboardGuest | null>(null);
const loading = ref(false);
const errorMessage = ref("");
const actionError = ref("");
const actionMessage = ref("");
const savingStatus = ref(false);
const timelineLoading = ref(false);
const availabilityError = ref("");
const timelineBoxes = ref<TimelineBox[]>([]);
const selectedBoxId = ref("");
const cancelConfirmationOpen = ref(false);
const revertConfirmationOpen = ref(false);
const checkoutConfirmationOpen = ref(false);
const recheckInConfirmationOpen = ref(false);
const confirmedRollbackOpen = ref(false);
const confirmedCancelOpen = ref(false);
const checkedOutCancelOpen = ref(false);
const today = new Date();
const todayString = `${today.getFullYear()}-${String(today.getMonth() + 1).padStart(2, "0")}-${String(today.getDate()).padStart(2, "0")}`;

const suitableBoxes = computed(() => timelineBoxes.value.filter((candidate) =>
  candidate.isActive && candidate.boxType === pet.value?.type,
));
const freeBoxCount = computed(() => suitableBoxes.value.filter((candidate) => !isBoxBusy(candidate)).length);

function previousDate(value: string): string {
  const [year, month, day] = value.split("-").map(Number);
  const date = new Date(year, month - 1, day - 1);
  return `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, "0")}-${String(date.getDate()).padStart(2, "0")}`;
}

function isBoxBusy(candidate: TimelineBox): boolean {
  return candidate.bookings.some((item) => item.id !== booking.value?.id && item.status !== "CANCELLED");
}

async function loadAvailability(): Promise<void> {
  if (!booking.value || !pet.value || booking.value.status !== "PENDING") return;
  timelineLoading.value = true;
  availabilityError.value = "";
  selectedBoxId.value = "";
  try {
    const timeline = await getTimeline(booking.value.checkInDate, previousDate(booking.value.checkOutDate));
    timelineBoxes.value = timeline.boxes;
  } catch (error) {
    timelineBoxes.value = [];
    availabilityError.value = error instanceof Error ? error.message : "Не удалось проверить занятость боксов.";
  } finally {
    timelineLoading.value = false;
  }
}

async function loadBooking(): Promise<void> {
  const bookingId = Number(route.params.id);
  if (!Number.isInteger(bookingId) || bookingId < 1) {
    errorMessage.value = "Некорректный номер брони.";
    return;
  }

  loading.value = true;
  errorMessage.value = "";
  actionError.value = "";
  actionMessage.value = "";
  confirmedRollbackOpen.value = false;
  confirmedCancelOpen.value = false;
  checkedOutCancelOpen.value = false;
  revertConfirmationOpen.value = false;
  checkoutConfirmationOpen.value = false;
  recheckInConfirmationOpen.value = false;
  timelineBoxes.value = [];
  availabilityError.value = "";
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
    if (loadedBooking.status === "PENDING") await loadAvailability();
    else selectedBoxId.value = "";
  } catch (error) {
    errorMessage.value = error instanceof Error ? error.message : "Не удалось загрузить бронь.";
  } finally {
    loading.value = false;
  }
}

function actionErrorText(error: unknown): string {
  const message = error instanceof Error ? error.message : "Не удалось изменить бронь.";
  if (/CHECK_IN_TOO_EARLY|не раньше даты заезда/i.test(message)) {
    return "Заселить питомца можно не раньше даты заезда.";
  }
  if (/BOOKING_STATUS_CHANGED|INVALID_STATUS_TRANSITION/i.test(message)) {
    return "Статус брони уже изменился. Обновите карточку и повторите действие.";
  }
  if (/BOX_TYPE_MISMATCH/i.test(message)) return "Выбранный бокс не подходит этому питомцу.";
  if (/BOX_INACTIVE/i.test(message)) return "Этот бокс отключён. Выберите другой.";
  if (/BOX_NOT_FOUND/i.test(message)) return "Бокс больше не найден. Обновите список боксов.";
  if (/занят|занято|конфликт|overlap|occupied/i.test(message)) return "Бокс занят на выбранные даты. Выберите другой бокс.";
  return message;
}

async function setBookingStatus(status: "PENDING" | "CONFIRMED" | "CHECKED_IN" | "CHECKED_OUT" | "CANCELLED", successMessage: string): Promise<void> {
  if (!booking.value || savingStatus.value) return;
  savingStatus.value = true;
  actionError.value = "";
  actionMessage.value = "";
  try {
    booking.value = await updateBookingStatus(booking.value.id, status);
    if (booking.value.boxId === null) box.value = null;
    cancelConfirmationOpen.value = false;
    revertConfirmationOpen.value = false;
    checkoutConfirmationOpen.value = false;
    recheckInConfirmationOpen.value = false;
    confirmedRollbackOpen.value = false;
    confirmedCancelOpen.value = false;
    checkedOutCancelOpen.value = false;
    actionMessage.value = successMessage;
  } catch (error) {
    actionError.value = actionErrorText(error);
  } finally {
    savingStatus.value = false;
  }
}

async function confirmBooking(): Promise<void> {
  if (!booking.value || booking.value.status !== "PENDING" || savingStatus.value) return;
  const candidate = suitableBoxes.value.find((item) => item.id === Number(selectedBoxId.value));
  if (!candidate) {
    actionError.value = "Выберите свободный подходящий бокс.";
    return;
  }
  if (isBoxBusy(candidate)) {
    actionError.value = "Бокс уже занят на даты проживания. Обновите список и выберите другой.";
    await loadAvailability();
    return;
  }

  savingStatus.value = true;
  actionError.value = "";
  actionMessage.value = "";
  try {
    const updated = await updateBookingStatus(booking.value.id, "CONFIRMED", candidate.id);
    booking.value = updated;
    box.value = {
      id: candidate.id,
      name: candidate.name,
      size: candidate.size,
      boxType: candidate.boxType,
      isActive: candidate.isActive,
    };
    timelineBoxes.value = [];
    actionMessage.value = "Бронь подтверждена, бокс назначен.";
  } catch (error) {
    actionError.value = actionErrorText(error);
    if (/BOOKING_STATUS_CHANGED|занят|конфликт|overlap|occupied/i.test(error instanceof Error ? error.message : "")) {
      await loadAvailability();
    }
  } finally {
    savingStatus.value = false;
  }
}

async function cancelBooking(): Promise<void> {
  if (!booking.value || booking.value.status !== "PENDING" || savingStatus.value) return;
  savingStatus.value = true;
  actionError.value = "";
  actionMessage.value = "";
  try {
    booking.value = await updateBookingStatus(booking.value.id, "CANCELLED");
    box.value = null;
    timelineBoxes.value = [];
    cancelConfirmationOpen.value = false;
    actionMessage.value = "Заявка отменена.";
  } catch (error) {
    actionError.value = actionErrorText(error);
  } finally {
    savingStatus.value = false;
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

watch(() => route.params.id, () => void loadBooking(), { immediate: true });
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
        <p v-if="actionMessage" class="action-success" role="status">{{ actionMessage }}</p>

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
          <section v-if="booking.status === 'PENDING'" class="pending-actions" aria-label="Действия по новой заявке">
            <h2>Решение по заявке</h2>
            <p class="action-description">Для подтверждения выберите активный свободный бокс подходящего типа на весь период проживания.</p>
            <div class="box-picker">
              <label for="confirmation-box">Бокс для питомца</label>
              <select id="confirmation-box" v-model="selectedBoxId" :disabled="timelineLoading || savingStatus || Boolean(availabilityError)">
                <option value="">Выберите бокс</option>
                <option v-for="candidate in suitableBoxes" :key="candidate.id" :value="String(candidate.id)" :disabled="isBoxBusy(candidate)">
                  {{ candidate.name }} · {{ candidate.size }}{{ isBoxBusy(candidate) ? " · занят на эти даты" : " · свободен" }}
                </option>
              </select>
              <button type="button" class="text-action" :disabled="timelineLoading || savingStatus" @click="loadAvailability">
                {{ timelineLoading ? "Проверяем…" : "Проверить занятость" }}
              </button>
            </div>
            <p v-if="availabilityError" class="action-error" role="alert">{{ availabilityError }}</p>
            <p v-else-if="!timelineLoading && suitableBoxes.length === 0" class="action-hint">
              Нет активных боксов, подходящих этому питомцу.
            </p>
            <p v-else-if="!timelineLoading && freeBoxCount === 0" class="action-hint">
              Все подходящие боксы заняты на даты проживания.
            </p>
            <p v-if="actionError" class="action-error" role="alert">{{ actionError }}</p>
            <div v-if="cancelConfirmationOpen" class="cancel-confirmation" role="group" aria-label="Подтверждение отмены заявки">
              <span>Отменить эту заявку? Отменённую бронь нельзя восстановить.</span>
              <button type="button" class="danger-button" :disabled="savingStatus" @click="cancelBooking">
                {{ savingStatus ? "Отменяем…" : "Да, отменить" }}
              </button>
              <button type="button" class="secondary-button" :disabled="savingStatus" @click="cancelConfirmationOpen = false">Оставить заявку</button>
            </div>
            <div v-else class="pending-actions__buttons">
              <button type="button" class="danger-button danger-button--quiet" :disabled="savingStatus" @click="cancelConfirmationOpen = true">
                Отменить заявку
              </button>
              <button type="button" class="primary-button" :disabled="savingStatus || timelineLoading || Boolean(availabilityError) || !selectedBoxId || !suitableBoxes.some((candidate) => candidate.id === Number(selectedBoxId) && !isBoxBusy(candidate))" @click="confirmBooking">
                {{ savingStatus ? "Подтверждаем…" : "Подтвердить бронь" }}
              </button>
            </div>
          </section>
          <section v-else-if="booking.status === 'CONFIRMED'" class="pending-actions" aria-label="Заселение питомца">
            <h2>Заселение</h2>
            <p class="action-description">
              {{ booking.checkInDate > todayString
                ? `Заселение будет доступно с ${formatDate(booking.checkInDate)}.`
                : "Можно отметить фактическое заселение питомца." }}
            </p>
            <p v-if="actionError" class="action-error" role="alert">{{ actionError }}</p>
            <p class="action-description">После заселения backend создаст ежедневные задачи по уходу для этого проживания.</p>
            <div v-if="confirmedRollbackOpen" class="cancel-confirmation" role="group" aria-label="Возврат брони в новые">
              <span>Вернуть бронь в статус «Новая»? Назначенный бокс будет снят.</span>
              <button type="button" class="primary-button" :disabled="savingStatus" @click="setBookingStatus('PENDING', 'Бронь возвращена в статус «Новая», назначение бокса снято.')">
                {{ savingStatus ? "Обновляем…" : "Да, вернуть" }}
              </button>
              <button type="button" class="secondary-button" :disabled="savingStatus" @click="confirmedRollbackOpen = false">Оставить подтверждённой</button>
            </div>
            <div v-else-if="confirmedCancelOpen" class="cancel-confirmation" role="group" aria-label="Подтверждение отмены брони">
              <span>Отменить подтверждённую бронь? Запись останется в системе со статусом «Отменена».</span>
              <button type="button" class="danger-button" :disabled="savingStatus" @click="setBookingStatus('CANCELLED', 'Бронь отменена. Запись сохранена в системе.')">
                {{ savingStatus ? "Отменяем…" : "Да, отменить" }}
              </button>
              <button type="button" class="secondary-button" :disabled="savingStatus" @click="confirmedCancelOpen = false">Назад</button>
            </div>
            <div v-else class="pending-actions__buttons">
              <button type="button" class="secondary-button" :disabled="savingStatus" @click="confirmedRollbackOpen = true">Вернуть в новые</button>
              <button type="button" class="danger-button danger-button--quiet" :disabled="savingStatus" @click="confirmedCancelOpen = true">Отменить бронь</button>
              <button
                type="button"
                class="primary-button"
                :disabled="savingStatus || booking.checkInDate > todayString"
                @click="setBookingStatus('CHECKED_IN', 'Питомец заселён. Дашборд и таймлайн покажут обновлённый статус при следующей загрузке.')"
              >
                {{ savingStatus ? "Заселяем…" : "Заселить питомца" }}
              </button>
            </div>
          </section>
          <section v-else-if="booking.status === 'CHECKED_IN'" class="pending-actions" aria-label="Возврат статуса брони">
            <h2>Бронь заселённого питомца</h2>
            <p class="action-description">Отметьте фактическое выселение или верните бронь в предыдущий статус, если заселение было отмечено ошибочно. Даты проживания и задачи ухода не изменяются.</p>
            <p v-if="actionError" class="action-error" role="alert">{{ actionError }}</p>
            <div v-if="revertConfirmationOpen" class="cancel-confirmation" role="group" aria-label="Подтверждение возврата статуса">
              <span>Вернуть бронь в статус «Подтверждена»? Задачи ухода останутся в списке.</span>
              <button type="button" class="primary-button" :disabled="savingStatus" @click="setBookingStatus('CONFIRMED', 'Статус брони возвращён на «Подтверждена».')">
                {{ savingStatus ? "Обновляем…" : "Да, вернуть статус" }}
              </button>
              <button type="button" class="secondary-button" :disabled="savingStatus" @click="revertConfirmationOpen = false">Оставить как есть</button>
            </div>
            <div v-else-if="checkoutConfirmationOpen" class="cancel-confirmation" role="group" aria-label="Подтверждение выселения">
              <span>Отметить питомца как выселенного? Даты брони останутся без изменений.</span>
              <button type="button" class="primary-button" :disabled="savingStatus" @click="setBookingStatus('CHECKED_OUT', 'Питомец отмечен как выселенный. Даты брони не менялись.')">
                {{ savingStatus ? "Обновляем…" : "Подтвердить выселение" }}
              </button>
              <button type="button" class="secondary-button" :disabled="savingStatus" @click="checkoutConfirmationOpen = false">Назад</button>
            </div>
            <div v-else class="pending-actions__buttons">
              <button type="button" class="primary-button" :disabled="savingStatus" @click="checkoutConfirmationOpen = true">
                Выселить питомца
              </button>
              <button type="button" class="secondary-button" :disabled="savingStatus" @click="revertConfirmationOpen = true">
                Вернуть в подтверждённые
              </button>
            </div>
          </section>
          <section v-else-if="booking.status === 'CHECKED_OUT'" class="pending-actions" aria-label="Возврат выселенного питомца">
            <h2>Питомец выселен</h2>
            <p class="action-description">Дата заезда и выезда сохранены без изменений. Если выселение было отмечено ошибочно, backend разрешает вернуть статус в «Заселён».</p>
            <p v-if="actionError" class="action-error" role="alert">{{ actionError }}</p>
            <div v-if="recheckInConfirmationOpen" class="cancel-confirmation" role="group" aria-label="Подтверждение возврата в заселённые">
              <span>Вернуть бронь в статус «Заселён»?</span>
              <button type="button" class="primary-button" :disabled="savingStatus" @click="setBookingStatus('CHECKED_IN', 'Статус брони возвращён на «Заселён».')">
                {{ savingStatus ? "Обновляем…" : "Да, вернуть статус" }}
              </button>
              <button type="button" class="secondary-button" :disabled="savingStatus" @click="recheckInConfirmationOpen = false">Оставить выселенной</button>
            </div>
            <div v-else-if="checkedOutCancelOpen" class="cancel-confirmation" role="group" aria-label="Подтверждение отмены выселенной брони">
              <span>Перевести запись в статус «Отменена»? Бронь останется в системе, она не будет удалена.</span>
              <button type="button" class="danger-button" :disabled="savingStatus" @click="setBookingStatus('CANCELLED', 'Бронь отмечена как отменённая. Запись сохранена в системе.')">
                {{ savingStatus ? "Обновляем…" : "Да, изменить статус" }}
              </button>
              <button type="button" class="secondary-button" :disabled="savingStatus" @click="checkedOutCancelOpen = false">Назад</button>
            </div>
            <div v-else class="pending-actions__buttons">
              <button type="button" class="secondary-button" :disabled="savingStatus" @click="recheckInConfirmationOpen = true">
                Вернуть в заселённые
              </button>
              <button type="button" class="danger-button danger-button--quiet" :disabled="savingStatus" @click="checkedOutCancelOpen = true">
                Отметить бронь отменённой
              </button>
            </div>
          </section>
          <section v-else-if="booking.status === 'CANCELLED'" class="cancelled-state" aria-label="Отменённая бронь">
            <h2>Бронь отменена</h2>
            <p>Запись сохранена в системе. Backend не разрешает дальнейшие переходы статуса и физическое удаление через этот сценарий.</p>
          </section>
          <p v-else class="read-only-note">Карточка доступна только для просмотра.</p>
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
.detail-heading + .action-success { margin: -8px 0 16px; }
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
.pending-actions { padding: 22px; border-top: 1px solid #e8ebf0; }
.cancelled-state { padding: 22px; border-top: 1px solid #e8ebf0; background: #fbfcfd; }
.cancelled-state h2 { margin: 0 0 7px; color: #a9322e; font-size: 15px; }
.cancelled-state p { margin: 0; color: #748096; font-size: 12px; line-height: 1.5; }
.pending-actions h2 { margin: 0 0 7px; font-size: 16px; }
.action-description { margin: 0 0 16px; color: #748096; font-size: 12px; line-height: 1.5; }
.box-picker { display: flex; flex-wrap: wrap; align-items: end; gap: 10px; }
.box-picker label { display: grid; min-width: min(100%, 300px); gap: 6px; color: #69758b; font-size: 11px; font-weight: 700; }
.box-picker select { height: 40px; padding: 8px 10px; border: 1px solid #dfe4ec; border-radius: 7px; color: #29364a; background: #fff; font: inherit; font-size: 13px; }
.box-picker select:disabled { background: #f4f6f8; }
.text-action { padding: 8px 0; border: 0; color: #315fc9; background: transparent; font: inherit; font-size: 12px; cursor: pointer; }
.text-action:disabled { opacity: 0.6; cursor: wait; }
.action-hint,.action-error,.action-success { margin: 12px 0 0; font-size: 12px; line-height: 1.5; }
.action-hint { color: #748096; }
.action-error { color: #a9322e; }
.action-success { color: #16764d; }
.pending-actions__buttons { display: flex; flex-wrap: wrap; justify-content: flex-end; gap: 9px; margin-top: 18px; }
.primary-button,.secondary-button,.danger-button { min-height: 38px; padding: 8px 13px; border: 0; border-radius: 7px; font: inherit; font-size: 12px; cursor: pointer; }
.primary-button { color: #fff; background: #202a3a; }
.secondary-button { color: #39465b; background: #eef1f5; }
.danger-button { color: #fff; background: #b43a35; }
.danger-button--quiet { color: #a9322e; background: #fff0ef; }
.primary-button:disabled,.secondary-button:disabled,.danger-button:disabled { opacity: 0.55; cursor: not-allowed; }
.cancel-confirmation { display: flex; flex-wrap: wrap; align-items: center; gap: 9px; margin-top: 18px; padding: 12px; border: 1px solid #f1d0ce; border-radius: 8px; background: #fff8f7; }
.cancel-confirmation span { flex: 1 1 100%; color: #74302c; font-size: 12px; }
.read-only-note { margin: 0; padding: 13px 22px; border-top: 1px solid #e8ebf0; color: #748096; background: #fbfcfd; font-size: 11px; }
.detail-state { padding: 48px 16px; color: #748096; text-align: center; font-size: 13px; }
.detail-error { padding: 18px; border-radius: 9px; color: #a9322e; background: #fff0ef; font-size: 13px; }
.detail-error button { border: 0; padding: 0; color: inherit; background: transparent; font: inherit; text-decoration: underline; cursor: pointer; }
@media (max-width: 600px) { .booking-detail-page { width: calc(100% - 28px); padding-top: 28px; } h1 { font-size: 23px; } .detail-grid { grid-template-columns: 1fr; gap: 18px; padding: 20px 16px; } .detail-section--pet,.comment-section,.pending-actions,.cancelled-state { padding-right: 16px; padding-left: 16px; } .read-only-note { padding-right: 16px; padding-left: 16px; } .box-picker { align-items: stretch; flex-direction: column; } .box-picker select { width: 100%; } .pending-actions__buttons > button { flex: 1 1 100%; } }
</style>
