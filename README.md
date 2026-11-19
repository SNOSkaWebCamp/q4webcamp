# 🐾 ZooCRM

> **CRM-система для зоо-передержек** (Команда **Q4**).  
> Платформа для автоматизации учета номерного фонда (боксов), контроля бронирований и управления ежедневным расписанием процедур для питомцев.

---

## 👥 Команда Q4

* **Backend-разработчик:** [@fluoixcore](https://github.com/fluoixcore)
* **Frontend-разработчик:** [@ollgazzh](https://github.com/ollgazzh)
* **UI/UX дизайнер:** [@anastasiamadagueva-byte](https://github.com/anastasiamadagueva-byte)
* **Системный аналитик:** [@katyach2007-star](https://github.com/katyach2007-star)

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
* **Безопасность и Auth:** JWT (Access + Refresh токены), BCrypt
* **Сборщик:** Gradle (Kotlin DSL)

### Frontend
* *(Стек будет дополнен фронтенд-разработчиком)*

---

## ✨ Ключевые возможности MVP

* 🔐 **Ролевая модель доступа (RBAC):**
  * `Сотрудник` — управление боксами, подтверждение броней, отметка чек-боксов в расписании.
  * `Хозяин питомца` — создание заявок на передержку, карточки питомцев, просмотр статуса проживания.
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
* Node.js *(для фронтенда)*

### 2. Запуск бэкенда
```bash
# 1. Запуск базы данных в Docker
docker-compose up -d

# 2. Запуск Ktor сервера
./gradlew run
```
Сервер будет доступен по адресу: `http://localhost:8080`  
Эндпоинт проверки работоспособности: `GET http://localhost:8080/api/v1/health`

### 3. Запуск фронтенда
*(Инструкция будет дополнена фронтенд-разработчиком)*
