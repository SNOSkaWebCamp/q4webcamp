<script setup lang="ts">
import { computed, onMounted, ref } from "vue";
import { useRouter } from "vue-router";
import { createPet, getPets, type PetRecord, type PetType } from "../api/crm";
import { authSession, endSession } from "../api/session";

const router = useRouter();
const pets = ref<PetRecord[]>([]);
const loading = ref(false);
const errorMessage = ref("");
const search = ref("");
const createOpen = ref(false);
const creating = ref(false);
const createError = ref("");
const createSuccess = ref("");
const petName = ref("");
const petType = ref<PetType | "">("");
const petBreed = ref("");
const petBirthDate = ref("");
const petDiet = ref("");
const petCare = ref("");
const feedingTimes = ref<string[]>([]);
const nextFeedingTime = ref("");
const filteredPets = computed(() => {
  const query = search.value.trim().toLocaleLowerCase("ru");
  if (!query) return pets.value;
  return pets.value.filter((pet) => `${pet.name} ${pet.breed ?? ""}`.toLocaleLowerCase("ru").includes(query));
});

async function loadPets(): Promise<void> {
  loading.value = true;
  errorMessage.value = "";
  try {
    pets.value = await getPets();
  } catch (error) {
    errorMessage.value = error instanceof Error ? error.message : "Не удалось загрузить питомцев.";
  } finally {
    loading.value = false;
  }
}

function logout(): void {
  endSession();
  void router.replace("/login");
}

function typeLabel(type: PetRecord["type"]): string {
  return type === "DOG" ? "Собака" : "Кошка";
}

function closeCreateForm(): void {
  createOpen.value = false;
  createError.value = "";
  petName.value = "";
  petType.value = "";
  petBreed.value = "";
  petBirthDate.value = "";
  petDiet.value = "";
  petCare.value = "";
  feedingTimes.value = [];
  nextFeedingTime.value = "";
}

function addFeedingTime(): void {
  if (!nextFeedingTime.value || feedingTimes.value.length >= 12 || feedingTimes.value.includes(nextFeedingTime.value)) return;
  feedingTimes.value = [...feedingTimes.value, nextFeedingTime.value].sort();
  nextFeedingTime.value = "";
}

async function savePet(): Promise<void> {
  const cleanName = petName.value.trim();
  if (!cleanName || !petType.value || creating.value) return;
  creating.value = true;
  createError.value = "";
  createSuccess.value = "";
  try {
    const created = await createPet({
      name: cleanName,
      type: petType.value,
      breed: petBreed.value.trim() || null,
      birthDate: petBirthDate.value || null,
      dietRestrictions: petDiet.value.trim() || null,
      careInstructions: petCare.value.trim() || null,
      feedingTimes: [...feedingTimes.value].sort(),
    });
    pets.value = [...pets.value, created];
    createSuccess.value = `Питомец «${created.name}» добавлен.`;
    closeCreateForm();
  } catch (error) {
    createError.value = error instanceof Error ? error.message : "Не удалось добавить питомца.";
  } finally {
    creating.value = false;
  }
}

onMounted(() => void loadPets());
</script>

<template>
  <div class="owner-app">
    <aside class="owner-sidebar">
      <RouterLink to="/owner/bookings" class="brand">ZooCRM</RouterLink>
      <nav class="owner-nav" aria-label="Разделы владельца">
        <RouterLink :to="{ name: 'owner-bookings', query: { new: '1' } }">Новая заявка</RouterLink>
        <RouterLink to="/owner/bookings">Мои заявки</RouterLink>
        <RouterLink :to="{ name: 'owner-bookings', query: { reports: '1' } }">Отчёты по питомцам</RouterLink>
      </nav>
      <div class="owner-identity">
        <span>{{ authSession.user?.fullName || "Владелец" }}</span>
        <button type="button" @click="logout">Выйти</button>
      </div>
    </aside>

    <main class="pets-page">
      <div class="page-heading">
        <div>
          <p class="eyebrow">Личный кабинет</p>
          <h1>Мои питомцы</h1>
          <p class="subtitle">Здесь собрана информация о ваших питомцах.</p>
        </div>
        <div class="heading-actions">
          <label class="search-field">
            <span class="visually-hidden">Поиск по имени или породе</span>
            <input v-model="search" type="search" placeholder="Поиск по имени или породе">
          </label>
          <button type="button" class="primary-button" @click="createOpen = !createOpen; createError = ''">
            {{ createOpen ? "Закрыть форму" : "Добавить питомца" }}
          </button>
        </div>
      </div>

      <form v-if="createOpen" class="pet-form" @submit.prevent="savePet">
        <div class="form-heading"><h2>Новый питомец</h2><p>Заполните основные данные и рекомендации по уходу.</p></div>
        <div class="form-grid">
          <label>Кличка<input v-model="petName" required maxlength="50" autocomplete="off" placeholder="Например, Ричи"></label>
          <label>Тип животного<select v-model="petType" required><option disabled value="">Выберите тип</option><option value="CAT">Кошка</option><option value="DOG">Собака</option></select></label>
          <label>Порода<input v-model="petBreed" maxlength="50" placeholder="Необязательно"></label>
          <label>Дата рождения<input v-model="petBirthDate" type="date" :max="new Date().toISOString().slice(0, 10)"></label>
          <label class="wide-field">Особенности питания<textarea v-model="petDiet" maxlength="2000" rows="2" placeholder="Аллергии, ограничения и предпочтения"></textarea></label>
          <label class="wide-field">Инструкции по уходу<textarea v-model="petCare" maxlength="2000" rows="2" placeholder="Лекарства, привычки и другие важные детали"></textarea></label>
        </div>
        <div class="feeding-editor">
          <label>Время кормления<input v-model="nextFeedingTime" type="time" :disabled="feedingTimes.length >= 12" @keydown.enter.prevent="addFeedingTime"></label>
          <button type="button" class="secondary-button" :disabled="!nextFeedingTime || feedingTimes.length >= 12" @click="addFeedingTime">Добавить время</button>
          <span class="feeding-hint">Не более 12 раз в день</span>
        </div>
        <ul v-if="feedingTimes.length" class="feeding-list" aria-label="Время кормления">
          <li v-for="time in feedingTimes" :key="time"><span>{{ time }}</span><button type="button" :aria-label="`Удалить время ${time}`" @click="feedingTimes = feedingTimes.filter((item) => item !== time)">×</button></li>
        </ul>
        <p v-if="createError" class="form-error" role="alert">{{ createError }}</p>
        <div class="form-actions">
          <button type="button" class="secondary-button" :disabled="creating" @click="closeCreateForm">Отмена</button>
          <button type="submit" class="primary-button" :disabled="creating || !petName.trim() || !petType">{{ creating ? "Добавляем…" : "Сохранить питомца" }}</button>
        </div>
      </form>
      <p v-if="createSuccess" class="success-message" role="status">{{ createSuccess }}</p>

      <div v-if="!loading && !errorMessage" class="list-summary" aria-live="polite">
        {{ pets.length }} {{ pets.length === 1 ? "питомец" : pets.length >= 2 && pets.length <= 4 ? "питомца" : "питомцев" }}
      </div>
      <p v-if="loading" class="state-card">Загружаем список питомцев…</p>
      <div v-else-if="errorMessage" class="state-card error-state" role="alert">
        <span>{{ errorMessage }}</span>
        <button type="button" @click="loadPets">Повторить</button>
      </div>
      <div v-else-if="pets.length === 0" class="state-card empty-state">
        <span class="empty-icon" aria-hidden="true">♡</span>
        <h2>Питомцев пока нет</h2>
        <p>Когда вы добавите питомца, его данные появятся здесь.</p>
      </div>
      <div v-else-if="filteredPets.length === 0" class="state-card">По запросу ничего не найдено.</div>
      <section v-else class="pet-grid" aria-label="Список ваших питомцев">
        <article v-for="pet in filteredPets" :key="pet.id" class="pet-card">
          <div class="pet-card__top">
            <span class="pet-avatar" aria-hidden="true">{{ pet.type === "DOG" ? "П" : "К" }}</span>
            <span class="pet-type">{{ typeLabel(pet.type) }}</span>
          </div>
          <h2>{{ pet.name }}</h2>
          <p class="breed">{{ pet.breed || "Порода не указана" }}</p>
          <dl>
            <div v-if="pet.birthDate"><dt>Дата рождения</dt><dd>{{ pet.birthDate }}</dd></div>
            <div v-if="pet.feedingTimes.length">
              <dt>Время кормления</dt>
              <dd>{{ pet.feedingTimes.join(", ") }}</dd>
            </div>
            <div v-if="pet.dietRestrictions">
              <dt>Питание</dt>
              <dd>{{ pet.dietRestrictions }}</dd>
            </div>
            <div v-if="pet.careInstructions">
              <dt>Уход</dt>
              <dd>{{ pet.careInstructions }}</dd>
            </div>
          </dl>
          <span class="pet-id">Питомец #{{ pet.id }}</span>
        </article>
      </section>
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
.owner-identity { display: grid; gap: 8px; margin-top: auto; padding-top: 18px; border-top: 1px solid #edf0f4; color: #485368; font-size: 12px; }.pets-page { width: min(1120px, calc(100% - 48px)); margin: 0 auto; padding: 42px 0 56px; }
.page-heading { display: flex; justify-content: space-between; align-items: end; gap: 20px; margin-bottom: 18px; }
.eyebrow { margin: 0 0 7px; color: #748096; font-size: 11px; font-weight: 700; text-transform: uppercase; }
h1 { margin: 0; color: #202a3a; font-size: 29px; }
.subtitle { margin: 8px 0 0; color: #748096; font-size: 14px; }
.search-field input { width: min(300px, 34vw); height: 40px; padding: 0 12px; border: 1px solid #dfe4ec; border-radius: 7px; color: #29364a; background: #fff; font: inherit; font-size: 13px; }
.heading-actions { display: flex; flex-wrap: wrap; justify-content: flex-end; gap: 9px; }
.primary-button,.secondary-button { min-height: 40px; padding: 9px 13px; border: 0; border-radius: 7px; color: #fff; background: #202a3a; font: inherit; font-size: 12px; cursor: pointer; }
.secondary-button { border: 1px solid #dfe4ec; color: #39465b; background: #fff; }
.primary-button:disabled,.secondary-button:disabled { cursor: not-allowed; opacity: .55; }
.pet-form { display: grid; gap: 14px; margin-bottom: 18px; padding: 18px; border: 1px solid #dfe4ec; border-radius: 10px; background: #fff; }
.form-heading h2 { margin: 0; color: #29364a; font-size: 17px; }
.form-heading p { margin: 5px 0 0; color: #748096; font-size: 12px; }
.form-grid { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 12px; }
.form-grid label,.feeding-editor label { display: grid; gap: 6px; color: #69758b; font-size: 11px; font-weight: 700; }
.form-grid input,.form-grid select,.form-grid textarea,.feeding-editor input { width: 100%; min-width: 0; padding: 9px 10px; border: 1px solid #dfe4ec; border-radius: 6px; color: #29364a; background: #fff; font: inherit; font-size: 13px; }
.form-grid input,.form-grid select,.feeding-editor input { height: 40px; }
.form-grid textarea { resize: vertical; line-height: 1.45; }
.wide-field { grid-column: 1 / -1; }
.feeding-editor { display: flex; flex-wrap: wrap; align-items: end; gap: 10px; }
.feeding-editor label { width: 180px; }
.feeding-hint { align-self: center; color: #8792a4; font-size: 11px; }
.feeding-list { display: flex; flex-wrap: wrap; gap: 7px; margin: -4px 0 0; padding: 0; list-style: none; }
.feeding-list li { display: flex; align-items: center; gap: 6px; padding: 4px 8px; border-radius: 6px; color: #315fc9; background: #edf3ff; font-size: 12px; }
.feeding-list button { border: 0; padding: 0; color: inherit; background: transparent; font-size: 17px; cursor: pointer; }
.form-error { margin: 0; color: #a9322e; font-size: 12px; }
.form-actions { display: flex; justify-content: flex-end; gap: 9px; }
.success-message { margin: 0 0 14px; padding: 11px 13px; border-radius: 8px; color: #16764d; background: #e8f5ee; font-size: 13px; }
.list-summary { margin: 0 0 14px; color: #748096; font-size: 12px; }
.pet-grid { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: 16px; }
.pet-card,.state-card { padding: 20px; border: 1px solid #e1e5eb; border-radius: 10px; background: #fff; }
.pet-card { min-width: 0; }
.pet-card__top { display: flex; justify-content: space-between; align-items: center; }
.pet-avatar,.empty-icon { display: grid; width: 44px; height: 44px; place-items: center; border-radius: 12px; color: #315fc9; background: #edf3ff; font-size: 18px; font-weight: 700; }
.pet-type { padding: 5px 8px; border-radius: 6px; color: #315fc9; background: #edf3ff; font-size: 11px; }
.pet-card h2 { overflow-wrap: anywhere; margin: 16px 0 4px; font-size: 19px; }
.breed { margin: 0 0 16px; color: #748096; font-size: 13px; }
.pet-card dl { display: grid; gap: 12px; margin: 0; }
.pet-card dl div { display: grid; gap: 4px; }
.pet-card dt { color: #8792a4; font-size: 10px; text-transform: uppercase; }
.pet-card dd { overflow-wrap: anywhere; margin: 0; color: #364257; font-size: 12px; line-height: 1.5; }
.pet-id { display: block; margin-top: 18px; padding-top: 11px; border-top: 1px solid #edf0f4; color: #8792a4; font-size: 10px; }
.state-card { padding: 38px 20px; color: #748096; text-align: center; font-size: 13px; }
.error-state { display: flex; justify-content: center; align-items: center; gap: 12px; color: #a9322e; background: #fff; }
.empty-state h2 { margin: 12px 0 6px; color: #29364a; font-size: 17px; }
.empty-state p { margin: 0; }
.empty-icon { margin: 0 auto; border-radius: 50%; font-size: 23px; }
.visually-hidden { position: absolute; width: 1px; height: 1px; overflow: hidden; clip: rect(0, 0, 0, 0); white-space: nowrap; }
@media (max-width: 800px) { .pet-grid { grid-template-columns: repeat(2, minmax(0, 1fr)); } }
@media (max-width: 620px) { .owner-app { grid-template-columns: 1fr; } .owner-sidebar { position: static; height: auto; gap: 14px; padding: 14px 16px; border-right: 0; border-bottom: 1px solid #e3e7ed; } .owner-nav { display: flex; flex-wrap: wrap; gap: 4px; margin-top: 0; } .owner-nav a { min-height: 34px; padding: 0 8px; font-size: 11px; } .owner-identity { display: flex; justify-content: space-between; align-items: center; margin-top: 0; padding-top: 10px; } }
@media (max-width: 560px) { .pets-page { width: calc(100% - 28px); padding-top: 28px; } .page-heading { align-items: stretch; flex-direction: column; } h1 { font-size: 25px; } .search-field input { width: 100%; } .heading-actions { align-items: stretch; flex-direction: column; } .form-grid { grid-template-columns: 1fr; } .wide-field { grid-column: auto; } .feeding-editor label { width: 100%; } .feeding-hint { align-self: auto; } .pet-grid { grid-template-columns: 1fr; } }
</style>
