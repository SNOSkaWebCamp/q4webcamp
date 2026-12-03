<script setup lang="ts">
import { useRouter } from "vue-router";
import { authSession, endSession } from "../api/session";

const router = useRouter();

function logout(): void {
  endSession();
  void router.replace("/login");
}
</script>

<template>
  <div class="admin-app">
    <header class="admin-header">
      <div class="admin-header__inner">
        <RouterLink class="admin-brand" to="/admin/timeline">Логотип</RouterLink>
        <nav class="admin-nav" aria-label="Разделы администратора">
          <RouterLink to="/admin/timeline" active-class="is-active">Таймлайн</RouterLink>
          <RouterLink to="/admin/dashboard" active-class="is-active">Дашборд</RouterLink>
          <RouterLink to="/admin/bookings" active-class="is-active">Новые заявки</RouterLink>
          <RouterLink to="/admin/boxes" active-class="is-active">Боксы</RouterLink>
        </nav>
        <button class="admin-user" type="button" @click="logout">
          <span>{{ authSession.user?.fullName || "Администратор" }}</span>
          <span class="admin-user__exit">Выйти</span>
        </button>
      </div>
    </header>
    <slot />
  </div>
</template>

<style scoped>
.admin-app {
  min-height: 100vh;
  color: #202a3a;
  background: #fff;
  font-family: Arial, Helvetica, sans-serif;
}

.admin-header {
  height: 89px;
  border-bottom: 1px solid #dfe3e9;
}

.admin-header__inner {
  display: grid;
  width: min(1192px, calc(100% - 64px));
  height: 100%;
  margin: 0 auto;
  grid-template-columns: 1fr auto 1fr;
  align-items: center;
}

.admin-brand {
  color: #080a0d;
  font-size: 21px;
  font-weight: 700;
  text-decoration: none;
}

.admin-nav {
  display: flex;
  height: 100%;
  align-items: center;
  gap: 34px;
}

.admin-nav a {
  position: relative;
  display: flex;
  height: 100%;
  align-items: center;
  color: #515967;
  font-size: 14px;
  text-decoration: none;
}

.admin-nav a.is-active {
  color: #101318;
  font-weight: 700;
}

.admin-nav a.is-active::after {
  position: absolute;
  right: 0;
  bottom: 0;
  left: 0;
  height: 2px;
  background: #222b39;
  content: "";
}

.admin-user {
  display: flex;
  justify-self: end;
  align-items: center;
  gap: 12px;
  border: 0;
  padding: 8px 0 8px 12px;
  color: #101318;
  background: transparent;
  font-size: 14px;
  font-weight: 600;
  cursor: pointer;
}

.admin-user__exit {
  display: none;
  color: #657187;
  font-size: 12px;
  font-weight: 400;
}

.admin-user:hover .admin-user__exit {
  display: inline;
}

@media (max-width: 700px) {
  .admin-header {
    height: auto;
    min-height: 72px;
  }

  .admin-header__inner {
    width: min(100% - 32px, 1192px);
    grid-template-columns: 1fr auto;
  }

  .admin-brand {
    font-size: 18px;
  }

  .admin-nav {
    grid-row: 2;
    grid-column: 1 / -1;
    height: 43px;
    gap: 26px;
  }

  .admin-nav a {
    font-size: 13px;
  }

  .admin-user {
    grid-row: 1;
    grid-column: 2;
    font-size: 12px;
  }
}
</style>
