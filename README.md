# OTP Guard Service

Backend-сервис защиты операций одноразовыми кодами (OTP)

## Документация

| Документ | Описание |
|---|---|
| [evidence/verification.md](evidence/verification.md) | Пошаговая верификация всех 12 критериев оценки |
| [evidence/README.md](evidence/README.md) | Доказательства работы всех каналов: логи, файлы, скриншоты |
| [evidence/curl_demo.sh](evidence/curl_demo.sh) | Демо-скрипт: проверяет все каналы и роли за один запуск |

## Доказательства работы каналов

Все четыре канала проверены реальными инструментами (не заглушками):

| Канал | Инструмент | Доказательство |
|---|---|---|
| FILE | встроенный | [`evidence/guard_otp_codes.txt`](evidence/guard_otp_codes.txt) |
| EMAIL | Mailhog (SMTP-эмулятор, Docker) | [`screenshots/email_mailhog-1.png`](evidence/screenshots/email_mailhog-1.png) |
| SMS | SMPPSim 2.6.3 (SMPP-эмулятор, Docker) | [`evidence/smppsim_real_delivery.log`](evidence/smppsim_real_delivery.log) |
| TELEGRAM | Telegram Bot API (реальный бот) | [`screenshots/telegram_bot_message-1.png`](evidence/screenshots/telegram_bot_message-1.png) |

Подробнее: [evidence/README.md](evidence/README.md)

```bash
# Быстрая проверка всего проекта одной командой:
bash evidence/curl_demo.sh
```

---

## Стек

| | |
|---|---|
| Java | 21 |
| Build | Gradle 8.7 (Kotlin DSL) |
| HTTP | `com.sun.net.httpserver` (JDK built-in) |
| DB | PostgreSQL 17 + JDBC (без ORM) |
| Auth | JJWT 0.12.6 + BCrypt 0.10.2 |
| Logging | SLF4J 2.0.16 + Logback 1.5.12 |

---

## Быстрый старт (5 шагов)

### Требования
- Java 21+ (`java -version`)
- Docker Desktop

### Шаг 1 - Создать конфиги

```bash
cp .env.example .env
cp src/main/resources/db.properties.example src/main/resources/db.properties
```

Открыть `.env` и заполнить:

```bash
# Сгенерировать JWT секрет (скопировать вывод команды):
openssl rand -base64 32
```

Вставить результат в `.env`:

```
GUARD_JWT_SECRET=<результат openssl>
DB_URL=jdbc:postgresql://localhost:5432/otpguard
DB_USERNAME=guard
DB_PASSWORD=guard123
```

### Шаг 2 – Запустить PostgreSQL

```bash
docker compose up -d
```

Проверить:
```bash
docker compose ps   # статус должен быть healthy
```

### Шаг 3 – Собрать проект

```bash
./gradlew shadowJar
```

### Шаг 4 – Запустить сервис

```bash
java -jar build/libs/instrumental-otp-1.0.0.jar
```

При первом запуске в консоли появится:

```
═══════════════════════════════════════
  ADMIN ACCOUNT CREATED
  Login:    admin
  Password: <СКОПИРУЙТЕ ЭТОТ ПАРОЛЬ>
═══════════════════════════════════════
OTP Guard running at http://localhost:8080/api
```

> Если задать `OTP_ADMIN_PASSWORD=mypassword` в `.env` – пароль будет фиксированным.

### Шаг 5 – Запустить тесты

```bash
./gradlew test
# BUILD SUCCESSFUL – 50 tests, 0 failures

#  Отчёт в браузере:
open build/reports/tests/test/index.html
```

---

## Настройка каналов доставки

По умолчанию все каналы работают в режиме эмуляции (код пишется в лог).
Для реальной отправки запустить инструменты и скопировать конфиги:

**EMAIL** - Mailhog (SMTP-эмулятор, веб-UI на `http://localhost:8025`):
```bash
docker run -d --name mailhog -p 1025:1025 -p 8025:8025 mailhog/mailhog
cp src/main/resources/email.properties.example src/main/resources/email.properties
./gradlew shadowJar
```

**SMS** - SMPPSim (SMPP-эмулятор):
```bash
docker run -d --name smppsim -p 2775:2775 jookies/smppsim
cp src/main/resources/sms.properties.example src/main/resources/sms.properties
./gradlew shadowJar
```

**TELEGRAM** - добавить в `.env` (пересборка не нужна):
```bash
TELEGRAM_BOT_TOKEN=<токен от @BotFather>
TELEGRAM_CHAT_ID=<ваш chat_id>
```

**FILE** - настройка не нужна, всегда пишет в `guard_otp_codes.txt`.

Подробнее: [evidence/README.md](evidence/README.md)

---

## API

Все эндпоинты на порту `8080`. Защищённые требуют заголовок `Authorization: Bearer <token>`.

### Публичные

```bash
# Регистрация пользователя
POST /api/register
Body: {"username":"javan", "password":"pass123"}
# Роль по умолчанию: USER. Добавить "role":"ADMIN" – только если нет admin

# Вход → JWT токен
POST /api/login
Body: {"username":"javan", "password":"pass123"}
Response: {"token":"...", "username":"javan", "role":"USER"}
```

### Пользовательские (JWT обязателен)

```bash
# Сгенерировать OTP-код
POST /api/otp/generate
Body: {"operationId":"...", "channel":"FILE|EMAIL|SMS|TELEGRAM", "destination":"..."}
Response: {"operationId":"...", "channel":"...", "validUntil":"..."}

# Валидировать OTP-код
POST /api/otp/validate
Body: {"operationId":"...", "code":"123456"}
Response: {"valid":true, "message":"Code accepted"}
```

### Административные (JWT + роль ADMIN)

```bash
# Просмотр конфигурации OTP
GET /api/admin/config

# Обновление конфигурации
PUT /api/admin/config
Body: {"codeLength":6, "ttlSeconds":300}
# codeLength: 4-10 | ttlSeconds: 30-3600

# Список пользователей (без admin)
GET /api/admin/users

# Удаление пользователя по id
DELETE /api/admin/users/{id}
```

---

## Каналы доставки

| Канал | Конфиг | Без конфига |
|---|---|---|
| **FILE** | – | Всегда пишет в `guard_otp_codes.txt` в корне проекта |
| **EMAIL** | `email.properties` (из `email.properties.example`) | Эмуляция в лог |
| **SMS** | `sms.properties` (из `sms.properties.example`) | Эмуляция в лог |
| **TELEGRAM** | `telegram.properties` или env `TELEGRAM_BOT_TOKEN`/`TELEGRAM_CHAT_ID` | Эмуляция в лог |

Каналы без конфигурации пишут в лог: `[EMAIL EMULATION] To=... Code=...`

---

## Переменные окружения

| Переменная | Обязательна | Описание |
|---|---|---|
| `GUARD_JWT_SECRET` | **Да** | Секрет для JWT – генерировать: `openssl rand -base64 32` |
| `DB_URL` | **Да** | JDBC URL: `jdbc:postgresql://localhost:5432/otpguard` |
| `DB_USERNAME` | **Да** | Пользователь БД |
| `DB_PASSWORD` | **Да** | Пароль БД |
| `OTP_ADMIN_PASSWORD` | Нет | Пароль admin (если не задан – генерируется и выводится в лог) |
| `OTP_ADMIN_USERNAME` | Нет | Логин admin (по умолчанию `admin`) |
| `GUARD_JWT_EXPIRATION_MS` | Нет | TTL токена в мс (по умолчанию `86400000` = 24ч) |

> Все переменные можно задать в файле `.env` в корне проекта (создать из `.env.example`).

---

## База данных

Таблицы создаются автоматически при первом запуске:

| Таблица | Назначение |
|---|---|
| `accounts` | Пользователи: логин, BCrypt-хеш пароля, роль |
| `service_config` | Конфигурация OTP: длина кода, TTL |
| `protection_codes` | OTP-коды: статус ACTIVE/USED/EXPIRED, срок действия |

**DB constraints:**
- `one_admin` – уникальный partial index: только один ADMIN в системе
- `one_active_per_operation` – один активный код на операцию (accountId + operationId)

---

## Структура проекта

```
src/main/java/ru/mifi/otpguard/
├── GuardLauncher.java              # точка входа
├── auth/
│   ├── AuthPrincipal.java          # record {accountId, login, role}
│   └── TokenManager.java           # JWT: генерация, валидация, извлечение claims
├── core/
│   ├── AccountService.java         # регистрация, аутентификация (BCrypt)
│   └── ProtectionService.java      # генерация OTP, валидация, Expiry scheduler
├── delivery/
│   ├── DeliveryChannel.java        # interface
│   ├── DeliveryDispatcher.java     # registry-паттерн, диспатч по каналу
│   ├── FileDeliveryChannel.java    # → guard_otp_codes.txt
│   ├── MailDeliveryChannel.java    # → SMTP
│   ├── SmsDeliveryChannel.java     # → SMPP
│   └── TelegramDeliveryChannel.java# → Telegram Bot API
├── domain/                         # сущности
│   ├── Account.java
│   ├── AccountRole.java            # ADMIN / USER
│   ├── CodeState.java              # ACTIVE / EXPIRED / USED
│   ├── DeliveryType.java           # EMAIL / SMS / TELEGRAM / FILE
│   ├── ProtectionCode.java
│   └── ServiceSettings.java
├── infrastructure/
│   ├── AppConfig.java              # загрузка env (из .env и системных переменных)
│   └── DataSourceManager.java      # JDBC connection pool
├── repository/                     # DAO-слой (JDBC, без ORM)
│   ├── AccountRepository.java
│   ├── ProtectionCodeRepository.java
│   └── SettingsRepository.java
└── server/                         # API-слой
    ├── AbstractEndpoint.java       # базовый HttpHandler: auth helpers, JSON helpers
    ├── RequestRouter.java          # маршрутизатор (оригинальный паттерн)
    ├── RegistrationEndpoint.java   # POST /api/register
    ├── AuthEndpoint.java           # POST /api/login
    ├── CodeGenerationEndpoint.java # POST /api/otp/generate
    ├── CodeVerificationEndpoint.java # POST /api/otp/validate
    ├── AdminSettingsEndpoint.java  # GET/PUT /api/admin/config
    └── AdminUsersEndpoint.java     # GET/DELETE /api/admin/users

src/main/resources/
├── db/
│   └── V1__init.sql                # DDL: таблицы + partial unique indexes
├── logback.xml                     # SLF4J/Logback: консоль + rolling file (7 дней)
├── email.properties.example        # шаблон конфига SMTP → скопировать в email.properties
├── sms.properties.example          # шаблон конфига SMPP → скопировать в sms.properties
└── telegram.properties.example     # шаблон конфига Telegram Bot API

src/test/java/ru/mifi/otpguard/     # 50 тестов, 0 failures
├── auth/TokenManagerTest.java      # 8 тестов: issueToken, isValid, extractClaims
├── core/AccountServiceTest.java    # 7 тестов: регистрация, аутентификация, дубликаты
├── core/ProtectionServiceTest.java # 9 тестов: генерация кода, валидация, настройки
├── delivery/FileDeliveryChannelTest.java # 4 теста: запись файла, concurrent dispatch
├── domain/AccountTest.java         # 5 тестов
├── domain/DeliveryTypeTest.java    # 6 тестов: fromString, unknown channel
├── domain/ProtectionCodeTest.java  # 5 тестов
└── server/RequestRouterTest.java   # 6 тестов: маршрутизация, 404
```

## Технические решения

### Безопасность

- **BCrypt cost=12** (`AccountService.java`) - хэши паролей с повышенным cost; брутфорс требует в 4x больше времени чем при дефолтном cost=10
- **`SecureRandom` для OTP** (`ProtectionService.java`) - криптографически стойкий ГПСЧ (CSPRNG); предсказать следующий код по предыдущим невозможно
- **Атомарная валидация кода** (`ProtectionCodeRepository.java`) - один `UPDATE...WHERE state='ACTIVE' AND valid_until>NOW() RETURNING id`; race condition при одновременных запросах исключён без явных локов и транзакций
- **Двойная защита "один ADMIN"** - partial unique index `one_admin` в БД + проверка в `AccountService`; инвариант нельзя нарушить даже параллельными HTTP-запросами
- **JWT fail-fast** (`TokenManager.java`) - пустой `GUARD_JWT_SECRET` → исключение при старте сервиса, не в рантайме под нагрузкой
- **Валидация username** (`RegistrationEndpoint.java`) - только `[a-zA-Z0-9_]`, 3-50 символов; одно сообщение "Invalid credentials" для неверного логина и пароля - не раскрывает что именно неверно

### Надёжность

- **`FileDeliveryChannel.synchronized`** - запись OTP-кодов в файл потокобезопасна при конкурентных запросах
- **Daemon expiry watcher** (`ProtectionService.java`) - `setDaemon(true)` не блокирует JVM при shutdown; `scheduleAtFixedRate` запускает sweep каждые 60с независимо от нагрузки
- **Graceful shutdown** (`GuardLauncher.java`) - `Runtime.addShutdownHook` корректно завершает HTTP-сервер и планировщик при SIGTERM/SIGINT
- **DDL с `IF NOT EXISTS`** (`V1__init.sql`) - повторный запуск сервиса не ломает уже созданную схему
- **DB constraints как последний рубеж** - `CHECK (account_role IN ('ADMIN','USER'))`, `CHECK (code_state IN ('ACTIVE','EXPIRED','USED'))`, `CHECK (digit_count BETWEEN 4 AND 10)`; невалидные данные БД не примет даже при баге в коде
- **Partial index `idx_active_expiry`** - expiry sweep использует индекс по `valid_until` только по ACTIVE кодам, не full table scan
- **Partial index `one_active_per_operation`** - один активный код на операцию гарантирован на уровне БД, не только в коде
- **Graceful fallback каналов** - без конфига EMAIL/SMS/TELEGRAM пишут в лог `[EMAIL EMULATION] To=... Code=...`; сервис не падает при отсутствии внешних инструментов
- **Rolling log** (`logback.xml`) - ежедневная ротация, 7 дней истории; логи не накапливаются бесконечно на диске

### Архитектура

- **`RequestRouter`** (`server/RequestRouter.java`) - один `HttpContext("/")` + prefix matching через `LinkedHashMap`; оригинальный паттерн без фреймворков; маршруты `/api/admin/users/{id}` с path-параметрами обрабатываются корректно
- **`DeliveryDispatcher` registry pattern** - `HashMap<String, DeliveryChannel>` вместо if/else switch; новый канал добавляется без изменения диспетчера
- **`requireAuth/requireAdmin`** (`AbstractEndpoint.java`) - auth логика централизована в базовом классе, не дублируется в 7 endpoint-ах
- **`AuthPrincipal` record** (`auth/AuthPrincipal.java`) - Java 21 record; иммутабельный контейнер идентичности с `isAdmin()`
- **Request timing** (`AbstractEndpoint.java`) - `ThreadLocal<Long>` хранит время начала; latency каждого HTTP-запроса видна в `logs/otpguard.log`
- **Защита от самоудаления** (`AdminUsersEndpoint.java`) - `callerId.equals(targetId)` -> 400 Bad Request
