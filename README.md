# 🐾 ZooCRM

> **CRM-система для зоо-передержек** (Команда **Q4**).  
> Платформа для автоматизации учета номерного фонда (боксов), контроля бронирований и управления ежедневным расписанием процедур для питомцев.

---

## 👥 Команда Q4

* **Backend-разработчик:** [@fluoixcore](https://github.com/fluoixcore)
* **Frontend-разработчик:** [@ollgazzh](https://github.com/ollgazzh)
* **UI/UX дизайнер:** [@anastasiamadagueva-byte](https://github.com/anastasiamadagueva-byte)
* **Системный аналитик:** [@fluoixcore](https://github.com/fluoixcore)

---

## 🛠 Технологический стек

### Backend
![Kotlin](https://img.shields.io/badge/Kotlin-2.0+-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white)
![Ktor](https://img.shields.io/badge/Ktor-3.0+-087CFA?style=for-the-badge&logo=ktor&logoColor=white)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-16+-4169E1?style=for-the-badge&logo=postgresql&logoColor=white)
![Exposed](https://img.shields.io/badge/JetBrains%20Exposed-ORM-orange?style=for-the-badge)
![Docker](https://img.shields.io/badge/Docker-Compose-2496ED?style=for-the-badge&logo=docker&logoColor=white)

* **Фреймворк:** Ktor Server (Netty engine)
* **Язык:** Kotlin (JVM 21)
* **База данных:** PostgreSQL 16+
* **ORM / Data Access:** JetBrains Exposed (DSL / DAO)
* **Миграции:** Flyway
* **Безопасность и Auth:** JWT access token, BCrypt
* **Сборщик:** Gradle (Kotlin DSL)

### Frontend
Html, css, vue, vite, javascript, typescript

### 🎨 Макет интерфейса
[Открыть макет ZooCRM в Figma](https://www.figma.com/design/NJM1Jboilq8U5xXDrJKRP8/Untitled?node-id=2060-20&p=f)

---

## ✨ Ключевые возможности MVP

* 🔐 **Ролевая модель доступа (RBAC):**
  * `ADMIN` — управление боксами, подтверждение броней и ежедневными задачами; аккаунты создаются вручную.
  * `OWNER` — регистрация через форму, управление своими питомцами и заявками.
* 📅 **Таймлайн (Диаграмма Ганта):** Эффективная выдача занятости боксов за период без N+1 запросов.
* 🛡 **Защита от овербукинга (Double-Booking):** Исключение пересечения дат броней на уровне СУБД (PostgreSQL Exclusion Constraints).
* 📋 **Карта ежедневных задач:** Автоматическая генерация расписания процедур (кормление, выгул, медикаменты) при заселении постояльца.
* ⚙️ **Конечный автомат бронирования (State Machine):** Строгая смена статусов `Новая` → `Подтверждена` → `Заселено` → `Выселено`.

---

## 🏛 Архитектура бэкенд-сервиса

Проект построен по принципам **Clean Architecture** (Слоистой архитектуры):

```text
HTTP Request ──► [Routing / Endpoints]
                       │
                       ▼
                 [Service Layer] ──► (Валидация, бизнес-правила, State Machine)
                       │
                       ▼
               [Repository Layer] ──► (Exposed DSL, транзакции в корутинах)
                       │
                       ▼
                 [PostgreSQL 16]
```

---

## 🚀 Быстрый старт (Локальная разработка)

### 1. Требования
* JDK 21+
* Docker и Docker Compose
* Node.js 22.12+ и npm *(для фронтенда)*

### 2. Подготовка локальных настроек и запуск бэкенда

Все команды ниже выполняются из PowerShell. Сначала перейдите в корень клонированного репозитория и создайте локальный `.env` из шаблона:

```powershell
Copy-Item .env.example .env
```

Для локальной разработки в шаблоне уже указаны согласованные настройки PostgreSQL и Mailpit. `.env` хранит локальные значения и не должен попадать в Git.

Запустите PostgreSQL и локальный почтовый ящик:

```powershell
docker compose up -d postgres mailpit
Set-Location .\backend
.\gradlew.bat run
```

Ktor запустится на `http://localhost:8080`; проверить его доступность можно по адресу `http://localhost:8080/api/v1/health`. PostgreSQL сохраняет данные в Docker volume, а письма для локальной разработки отображаются в Mailpit на `http://localhost:8025`.

### 3. Запуск фронтенда

Откройте второе окно PowerShell, перейдите в корень репозитория и выполните:
```powershell
Set-Location .\frontend
npm ci
npm run dev
```

Откройте `http://127.0.0.1:5173/#/login`. Vite проксирует запросы `/api` на Ktor (`http://127.0.0.1:8080`). Регистрационные письма в локальном режиме можно посмотреть в Mailpit: `http://127.0.0.1:8025`.

Чтобы остановить локальные PostgreSQL и Mailpit, из корня репозитория выполните `docker compose down`. Данные PostgreSQL при этом останутся в Docker volume.

### Локальные аккаунты для демонстрации

Регистрация через приложение создаёт пользователя с ролью `OWNER` и корректно хеширует пароль. Для демонстрации зарегистрируйте через `http://127.0.0.1:5173/#/register` две локальные учётные записи, например `owner.demo@example.test` и `admin.demo@example.test`. Пароли задайте при регистрации, а коды подтверждения возьмите из Mailpit (`http://127.0.0.1:8025`). Первый аккаунт останется владельцем.

Чтобы сделать второй аккаунт администратором в **локальной Docker-базе**, откройте psql:

```powershell
docker compose exec postgres sh -lc 'psql -U "$POSTGRES_USER" -d "$POSTGRES_DB"'
```

В приглашении `psql` выполните запрос, указав адрес второго аккаунта:

```sql
UPDATE users
SET role = 'ADMIN'
WHERE LOWER(email) = LOWER('admin.demo@example.test')
  AND role = 'OWNER'
RETURNING email, role;
```

Убедитесь, что запрос вернул ровно одну строку с ролью `ADMIN`, затем выйдите из psql командой `\q`. В приложении выйдите из аккаунта и войдите снова, чтобы получить сессию с новой ролью. Это инструкция только для локальной базы из Docker Compose; не запускайте запрос на production-базе. Если `UPDATE` не вернул строку, сначала подтвердите регистрацию и адрес аккаунта.

Для сборки production-фронтенда выполните `npm ci` и `npm run build` в папке `frontend`, затем запустите backend. Ktor раздаёт собранную версию из `frontend/dist`.


