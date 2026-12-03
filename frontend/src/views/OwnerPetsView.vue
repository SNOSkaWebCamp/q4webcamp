<script setup lang="ts">
import { computed, onMounted, ref } from "vue";
import { useRouter } from "vue-router";
import { getPets, type PetRecord } from "../api/crm";
import { authSession, endSession } from "../api/session";

const router = useRouter();
const pets = ref<PetRecord[]>([]);
const loading = ref(false);
const errorMessage = ref("");
const search = ref("");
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

onMounted(() => void loadPets());
</script>

<template>
  <div class="owner-app">
    <header class="owner-header">
      <RouterLink to="/owner/pets" class="brand">ZooCRM</RouterLink>
      <div class="owner-identity">
        <span>{{ authSession.user?.fullName || "Владелец" }}</span>
        <button type="button" @click="logout">Выйти</button>
      </div>
    </header>

    <main class="pets-page">
      <div class="page-heading">
        <div>
          <p class="eyebrow">Личный кабинет</p>
          <h1>Мои питомцы</h1>
          <p class="subtitle">Здесь собрана информация о ваших питомцах.</p>
        </div>
        <label class="search-field">
          <span class="visually-hidden">Поиск по имени или породе</span>
          <input v-model="search" type="search" placeholder="Поиск по имени или породе">
        </label>
      </div>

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
.owner-app { min-height: 100vh; color: #202a3a; background: #f7f8fb; font-family: Arial, Helvetica, sans-serif; }
.owner-header { display: flex; height: 72px; justify-content: space-between; align-items: center; padding: 0 max(24px, calc((100% - 1120px) / 2)); border-bottom: 1px solid #e3e7ed; background: #fff; }
.brand { color: #202a3a; font-size: 20px; font-weight: 700; text-decoration: none; }
.owner-identity { display: flex; align-items: center; gap: 18px; color: #485368; font-size: 13px; }
.owner-identity button,.error-state button { border: 0; padding: 7px 0; color: #315fc9; background: transparent; font: inherit; cursor: pointer; }
.pets-page { width: min(1120px, calc(100% - 48px)); margin: 0 auto; padding: 42px 0 56px; }
.page-heading { display: flex; justify-content: space-between; align-items: end; gap: 20px; margin-bottom: 18px; }
.eyebrow { margin: 0 0 7px; color: #748096; font-size: 11px; font-weight: 700; text-transform: uppercase; }
h1 { margin: 0; color: #202a3a; font-size: 29px; }
.subtitle { margin: 8px 0 0; color: #748096; font-size: 14px; }
.search-field input { width: min(300px, 34vw); height: 40px; padding: 0 12px; border: 1px solid #dfe4ec; border-radius: 7px; color: #29364a; background: #fff; font: inherit; font-size: 13px; }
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
@media (max-width: 560px) { .owner-header { height: 64px; padding: 0 16px; } .owner-identity { gap: 10px; font-size: 12px; } .pets-page { width: calc(100% - 28px); padding-top: 28px; } .page-heading { align-items: stretch; flex-direction: column; } h1 { font-size: 25px; } .search-field input { width: 100%; } .pet-grid { grid-template-columns: 1fr; } }
</style>
