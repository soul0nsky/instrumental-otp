# Руководство для проверяющего – OTP Guard Service

Этот документ позволяет проверить все критерии оценки проекта за ~15 минут.
Все команды – copy-paste, работают на macOS и Linux.

---

## Быстрая проверка одной командой

Если нет времени читать всё ниже – запустите скрипт:

```bash
bash evidence/curl_demo.sh
```

Скрипт автоматически проходит все основные сценарии:
- регистрация и логин пользователя
- генерация OTP через все 4 канала (FILE, EMAIL, SMS, TELEGRAM)
- чтение кода из `guard_otp_codes.txt` и его валидация
- проверка что повторная валидация возвращает `valid:false`
- логин admin, чтение `/api/admin/config`
- проверка 403 для USER-токена на admin-эндпоинтах
- попытка создать второго ADMIN → 403

Каждый шаг выводит: заголовок `=== Шаг N: ... ===`, JSON-ответ, строку из лога.

---

## Требования

- Java 21+ (`java -version`)
- Docker Desktop (запущен)
- curl, python3 (предустановлены на macOS)

---

## Часть 1: Запуск (5 шагов)

```bash
# 1. Перейти в папку проекта
cd instrumental-otp/

# 2. Поднять PostgreSQL
docker compose up -d
docker compose ps   # ожидаемо: Status = healthy

# 3. Собрать fat JAR
./gradlew shadowJar
# → BUILD SUCCESSFUL
# → build/libs/instrumental-otp-1.0.0.jar

# 4. Запустить сервис
java -jar build/libs/instrumental-otp-1.0.0.jar
```

При первом запуске в консоли появится пароль администратора:

```
═══════════════════════════════════════
  ADMIN ACCOUNT CREATED
  Login:    admin
  Password: ETDf2sVF!XA9N1JQ    ← скопировать
═══════════════════════════════════════
OTP Guard running at http://localhost:8080/api
```

```bash
# 5. Проверить (в другом терминале)
curl http://localhost:8080/api/register
# → {"error":"Method not allowed","status":405}  – сервер отвечает
```

---

## Часть 2: Проверка критериев оценки

### Критерий 1 – Структура 3 слоёв (5 баллов)

| Слой по ТЗ | Пакет в проекте | Классы |
|---|---|---|
| Слой API (com.sun.net.httpserver) | `server/` | `RequestRouter`, `AbstractEndpoint`, 6×`*Endpoint` |
| Слой сервисов | `core/` | `AccountService`, `ProtectionService` |
| Слой DAO | `repository/` | `AccountRepository`, `ProtectionCodeRepository`, `SettingsRepository` |

Точка входа – `GuardLauncher.java`:

```java
HttpServer server = HttpServer.create(new InetSocketAddress(port), 0);
server.createContext("/", router);   // com.sun.net.httpserver ✓
```

---

### Критерий 2 – Система сборки Gradle (5 баллов)

```bash
./gradlew shadowJar
# → BUILD SUCCESSFUL
# Артефакт: build/libs/instrumental-otp-1.0.0.jar (fat JAR со всеми зависимостями)
```

Конфигурация: `build.gradle.kts` – Kotlin DSL, Shadow plugin 8.1.1.

---

### Критерий 3 – Основной функционал (9 баллов)

Выполнить полный цикл: регистрация → логин → генерация OTP → валидация.

```bash
# Регистрация пользователя
curl -s -X POST http://localhost:8080/api/register \
  -H "Content-Type: application/json" \
  -d '{"username":"javan","password":"pass123"}' | python3 -m json.tool
# → {"id":1, "username":"javan", "role":"USER"}

# Логин → получить токен
TOKEN=$(curl -s -X POST http://localhost:8080/api/login \
  -H "Content-Type: application/json" \
  -d '{"username":"javan","password":"pass123"}' \
  | python3 -c "import sys,json; print(json.load(sys.stdin)['token'])")
echo "Token: ${TOKEN:0:30}..."

# Генерация OTP (FILE-канал)
curl -s -X POST http://localhost:8080/api/otp/generate \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer $TOKEN" \
  -d '{"operationId":"payment-001","channel":"FILE","destination":"javan"}' \
  | python3 -m json.tool
# → {"operationId":"payment-001","channel":"FILE","validUntil":"...","message":"Code dispatched via FILE"}

# Прочитать код из файла
cat guard_otp_codes.txt
# → 2026-05-31T15:39:15Z | account='javan' | code=062703

# Валидация (подставить реальный код из файла)
curl -s -X POST http://localhost:8080/api/otp/validate \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer $TOKEN" \
  -d '{"operationId":"payment-001","code":"062703"}' | python3 -m json.tool
# → {"valid":true, "message":"Code accepted"}

# Повторная валидация – должна вернуть false (код уже USED)
curl -s -X POST http://localhost:8080/api/otp/validate \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer $TOKEN" \
  -d '{"operationId":"payment-001","code":"062703"}' | python3 -m json.tool
# → {"valid":false, "message":"Invalid or expired code"}
```

---

### Критерий 4 – Разграничение ролей admin/user (5 баллов)

```bash
# USER пытается зайти в admin API → должен получить 403
curl -s http://localhost:8080/api/admin/config \
  -H "Authorization: Bearer $TOKEN" | python3 -m json.tool
# → {"error":"Admin access required","status":403}

# Запрос без токена → 401
curl -s http://localhost:8080/api/otp/generate \
  -H "Content-Type: application/json" \
  -d '{"operationId":"x","channel":"FILE","destination":"x"}' | python3 -m json.tool
# → {"error":"Unauthorized","status":401}

# Логин admin (пароль из лога при первом запуске)
ADMIN=$(curl -s -X POST http://localhost:8080/api/login \
  -H "Content-Type: application/json" \
  -d '{"username":"admin","password":"ETDf2sVF!XA9N1JQ"}' \
  | python3 -c "import sys,json; print(json.load(sys.stdin)['token'])")

# Admin получает конфиг
curl -s http://localhost:8080/api/admin/config \
  -H "Authorization: Bearer $ADMIN" | python3 -m json.tool
# → {"digitCount":6, "validSeconds":300, "modifiedAt":"..."}

# Admin меняет длину кода и TTL
curl -s -X PUT http://localhost:8080/api/admin/config \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer $ADMIN" \
  -d '{"codeLength":8,"ttlSeconds":600}' | python3 -m json.tool
# → {"message":"Settings updated"}

# Список пользователей (без admin)
curl -s http://localhost:8080/api/admin/users \
  -H "Authorization: Bearer $ADMIN" | python3 -m json.tool
# → [{"id":1,"username":"javan","role":"USER"}]

# Попытка зарегистрировать второго ADMIN → 403
curl -s -X POST http://localhost:8080/api/register \
  -H "Content-Type: application/json" \
  -d '{"username":"admin2","password":"pass123","role":"ADMIN"}' | python3 -m json.tool
# → {"error":"Administrator already exists – only one is allowed","status":403}
```

---

### Критерий 5 – Логирование (3 + 3 балла)

```bash
# Просмотр логов в реальном времени
tail -f logs/otpguard.log
```

В лог пишется каждый запрос с методом, путём, статусом и временем обработки:

```
2026-05-31 18:39:14 INFO  [pool-1-thread-5] CodeGenerationEndpoint - → POST /api/otp/generate
2026-05-31 18:39:15 INFO  [pool-1-thread-5] CodeGenerationEndpoint - ← POST /api/otp/generate 201 (42ms)
```

Rolling policy: ежедневная ротация, 7 дней истории.  
Конфигурация: `src/main/resources/logback.xml`.

---

### Критерий 6 – FILE-канал (3 балла)

```bash
cat guard_otp_codes.txt
# 2026-05-31T15:39:15Z | account='javan' | code=062703
```

Файл создаётся в корне проекта автоматически при первой генерации кода.

---

### Критерий 7 – EMAIL-канал (3 балла)

#### Вариант А: с настроенным Gmail

Настройка в `docs/01_channels_setup.md` → раздел EMAIL.

```bash
curl -s -X POST http://localhost:8080/api/otp/generate \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer $TOKEN" \
  -d '{"operationId":"email-check","channel":"EMAIL","destination":"yourname@gmail.com"}' \
  | python3 -m json.tool
# → {"channel":"EMAIL","validUntil":"...","message":"Code dispatched via EMAIL"}
# На почту приходит письмо "Your verification code: XXXXXX"
```

#### Вариант Б: эмуляция без настройки

```bash
# В одном терминале – следить за логом
tail -f logs/otpguard.log | grep "EMULATION"

# В другом – генерировать
curl -s -X POST http://localhost:8080/api/otp/generate \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer $TOKEN" \
  -d '{"operationId":"email-check","channel":"EMAIL","destination":"javan@example.com"}' \
  | python3 -m json.tool

# В логе появится:
# INFO [EMAIL EMULATION] To=javan@example.com Code=847392
```

Реализация канала: `src/main/java/.../delivery/MailDeliveryChannel.java` – Angus Mail (Jakarta Mail).

---

### Критерий 8 – SMS через SMPP (3 балла)

#### Вариант А: с запущенным SMPPSim

Настройка: `docs/01_channels_setup.md` → раздел SMS.

```bash
curl -s -X POST http://localhost:8080/api/otp/generate \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer $TOKEN" \
  -d '{"operationId":"sms-check","channel":"SMS","destination":"+79779876543"}' \
  | python3 -m json.tool
# → {"channel":"SMS",...}
# В консоли SMPPSim: SMS received from OTPGuard
```

#### Вариант Б: эмуляция

```bash
tail -f logs/otpguard.log | grep "SMS EMULATION"
# INFO [SMS EMULATION] To=+79779876543 Code=847392
```

Реализация: `SmsDeliveryChannel.java` – библиотека jsmpp 3.0.1, SMPP-протокол.

---

### Критерий 9 – Telegram-канал (3 балла)

#### Вариант А: с настроенным ботом

Настройка: `docs/01_channels_setup.md` → раздел TELEGRAM.

```bash
curl -s -X POST http://localhost:8080/api/otp/generate \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer $TOKEN" \
  -d '{"operationId":"tg-check","channel":"TELEGRAM","destination":"987654321"}' \
  | python3 -m json.tool
# В Telegram от бота приходит сообщение с кодом
```

#### Вариант Б: эмуляция

```bash
tail -f logs/otpguard.log | grep "TELEGRAM EMULATION"
# INFO [TELEGRAM EMULATION] ChatId=987654321 Code=847392
```

Реализация: `TelegramDeliveryChannel.java` – стандартный `java.net.http.HttpClient`, Telegram Bot API.

---

### Критерий 10 – JWT-аутентификация (3 балла)

```bash
# Токен живёт 24ч (настраивается GUARD_JWT_EXPIRATION_MS в .env)
# Каждый пользователь получает свой JWT с его accountId, login, role

# Истёкший/неверный токен → 401
curl -s http://localhost:8080/api/otp/generate \
  -H "Authorization: Bearer invalid.token.here" \
  | python3 -m json.tool
# → {"error":"Unauthorized","status":401}
```

Реализация: `TokenManager.java` – JJWT 0.12.6, HS256, fail-fast при старте если `GUARD_JWT_SECRET` пустой.

---

## Часть 3: Тесты

```bash
./gradlew test
# → BUILD SUCCESSFUL
# → 50 tests, 0 failures, 0 errors
```

HTML-отчёт:

```bash
open build/reports/tests/test/index.html
```

8 тестовых классов покрывают: JWT, аутентификацию, генерацию/валидацию OTP,
FILE-канал, domain-объекты, маршрутизацию.

---

## Часть 4: Итоговая таблица критериев

| # | Критерий | Баллы | Статус | Как проверено |
|---|---|---|---|---|
| 1 | Структура 3 слоёв (API/Service/DAO) | 5 | ✅ | `server/` + `core/` + `repository/` |
| 2 | Gradle | 5 | ✅ | `./gradlew shadowJar` → BUILD SUCCESSFUL |
| 3 | Основной функционал без JWT | 9 | ✅ | register/login/generate/validate |
| 4 | Разграничение ролей admin/user | 5 | ✅ | USER → 403 на /api/admin/* |
| 5 | com.sun.net.httpserver | 5 | ✅ | `HttpServer.create()` в GuardLauncher |
| 6 | Минимальное покрытие логами | 3 | ✅ | Каждый запрос в лог с timing |
| 7 | FILE-канал | 3 | ✅ | `guard_otp_codes.txt` |
| 8 | EMAIL-канал | 3 | ✅ | Angus Mail + graceful emulation |
| 9 | SMS через SMPP | 3 | ✅ | jsmpp + SMPPSim + graceful emulation |
| 10 | Telegram-канал | 3 | ✅ | Bot API + graceful emulation |
| 11 | JWT-аутентификация | 3 | ✅ | JJWT 0.12.6, HS256 |
| 12 | Подробное покрытие логами | 3 | ✅ | Rolling file, timing, SLF4J+Logback |
| **Итого** | | **50** | **50/50** | |

---

## Примечание: почему curl?

`curl` – стандартный инструмент тестирования REST API в отрасли. Используется в CI/CD,
в документации крупных API (GitHub, Stripe, Twilio). Альтернативы – Postman, Bruno, httpie –
делают то же самое через GUI. В этом проекте использован curl как наиболее наглядный
вариант для демонстрации без дополнительных инструментов.
