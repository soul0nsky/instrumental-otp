# evidence/ – Доказательства работы всех каналов OTP Guard

Папка содержит логи, файлы и скриншоты, подтверждающие реальную работу всех
четырёх каналов доставки OTP-кодов. Каждый канал проверен не заглушкой,
а подключением к реальному инструменту.

---

## Содержимое папки

| Файл | Что доказывает |
|---|---|
| `smppsim_real_delivery.log` | SMS – лог SMPPSim с принятым SMPP-пакетом |
| `guard_otp_codes.txt` | FILE – реальные записи кодов в файл |
| `otpguard_demo.log` | Общий лог приложения за демо-прогон |
| `curl_demo.sh` | Bash-скрипт: воспроизводит все сценарии за один запуск |
| `screenshots/` | Скриншоты терминала, Mailhog, Telegram, отчёта тестов |

---

## FILE – сохранение кода в файл

**Инструмент:** встроенный канал, настройка не требуется.  
**Реализация:** `FileDeliveryChannel.java` – пишет в `guard_otp_codes.txt` в корне проекта.

**Доказательство:** файл `guard_otp_codes.txt` в этой папке.

```
[2026-05-31T18:11:17.134Z] login=javan  otp=847392
```

**Скриншот:** `screenshots/file_channel.png` – терминал с выводом `cat guard_otp_codes.txt`.

---

## EMAIL – отправка через SMTP (Mailhog)

**Инструмент:** [Mailhog](https://github.com/mailhog/MailHog) – локальный SMTP-эмулятор,
ловит письма в веб-интерфейс без реальной отправки.

**Запуск:**
```bash
docker run -d --name mailhog -p 1025:1025 -p 8025:8025 mailhog/mailhog
```

**Конфигурация** (`src/main/resources/email.properties`):
```properties
email.username=test@example.com
email.password=anything
email.from=otpguard@example.com
mail.smtp.host=localhost
mail.smtp.port=1025
mail.smtp.auth=false
mail.smtp.starttls.enable=false
```

**Реализация:** `MailDeliveryChannel.java` – Angus Mail (Jakarta Mail), SMTP.

**Доказательство:** письмо в Mailhog на `http://localhost:8025`.  
Тема: `Your OTP Guard Code`. Тело: `Your verification code: XXXXXX`.

**Скриншот:** `screenshots/email_mailhog.png` – веб-интерфейс Mailhog с письмом.

---

## SMS – отправка через SMPP (SMPPSim)

**Инструмент:** [SMPPSim 2.6.3](http://www.seleniumsoftware.com) – эмулятор SMSC,
реализует полный SMPP-протокол. Запущен в Docker.

**Запуск:**
```bash
docker run -d --name smppsim -p 2775:2775 jookies/smppsim
```

**Конфигурация** (`src/main/resources/sms.properties`):
```properties
smpp.host=localhost
smpp.port=2775
smpp.system_id=smppclient1
smpp.password=password
smpp.system_type=OTP
smpp.source_addr=OTPGuard
```

**Реализация:** `SmsDeliveryChannel.java` – библиотека `jsmpp:3.0.1` (указана в ТЗ),
SMPP BIND_TRANSMITTER → SUBMIT_SM → UNBIND.

**Доказательство:** файл `smppsim_real_delivery.log` – полный лог SMPPSim.

Ключевые строки:
```
system_id=smppclient1                         ← JAR подключился по SMPP
New transmitter session bound to SMPPSim      ← сессия открыта
dest_addr=+79779876543                        ← номер получателя
short_message=Your verification code: 341899  ← OTP передан в PDU
SUBMIT_SM_RESP cmd_status=0                   ← SMPPSim принял без ошибок
```

**Скриншот:** `screenshots/sms_smppsim.png` – терминал с выводом `docker logs smppsim`.

---

## TELEGRAM – отправка через Bot API

**Инструмент:** официальный [Telegram Bot API](https://core.telegram.org/bots/api).
Бот создан через @BotFather.

**Конфигурация** (`.env`, не коммитится):
```
TELEGRAM_BOT_TOKEN=<токен от BotFather>
TELEGRAM_CHAT_ID=<chat_id получателя>
```

**Реализация:** `TelegramDeliveryChannel.java` – стандартный `java.net.http.HttpClient`,
GET-запрос к `https://api.telegram.org/bot{TOKEN}/sendMessage`.

**Получение chat_id:**
```bash
# 1. Написать боту /start в Telegram
# 2. Открыть в браузере:
https://api.telegram.org/bot{TOKEN}/getUpdates
# В result[0].message.chat.id – нужное число
```

**Доказательство:** реальное сообщение от бота в Telegram.  
**Скриншот:** `screenshots/telegram_bot_message.png` – Telegram с входящим сообщением с кодом.

---

## Как воспроизвести самостоятельно

### Предварительные условия

```bash
# PostgreSQL
docker compose up -d

# SMPPSim (для SMS)
docker run -d --name smppsim -p 2775:2775 jookies/smppsim

# Mailhog (для EMAIL)
docker run -d --name mailhog -p 1025:1025 -p 8025:8025 mailhog/mailhog

# Telegram: заполнить TELEGRAM_BOT_TOKEN и TELEGRAM_CHAT_ID в .env

# Запустить сервис
./gradlew shadowJar
java -jar build/libs/instrumental-otp-1.0.0.jar
```

### Быстрая проверка

```bash
bash evidence/curl_demo.sh
```

Скрипт проходит 13 шагов: регистрация, логин, генерация OTP по всем каналам,
валидация, проверка ролей admin/user.

---

## Скриншоты

| Файл | Что показывает |
|---|---|
| `screenshots/guard_otp_codes-1.png` | `cat guard_otp_codes.txt` - записи OTP-кодов в файл |
| `screenshots/guard_otp_codes-2.png` | FILE-канал - дополнительный вид |
| `screenshots/email_mailhog-1.png` | Mailhog `http://localhost:8025` - входящее письмо |
| `screenshots/email_mailhog-2.png` | Mailhog - тело письма с кодом |
| `screenshots/email_mailhog-3.png` | Mailhog - дополнительный вид |
| `screenshots/smppsim_real_delivery-1.png` | SMPPSim - SUBMIT_SM с OTP-кодом в PDU |
| `screenshots/telegram_bot_message-1.png` | Telegram - входящее сообщение от бота с кодом |
| `screenshots/telegram_bot_message-2.png` | Telegram - дополнительный вид |
| `screenshots/telegram_bot_message-3.png` | Telegram - дополнительный вид |
| `screenshots/curl_demo-1.png` | curl_demo.sh - первая часть прогона |
| `screenshots/curl-demo-2.png` | curl_demo.sh - вторая часть прогона |
| `screenshots/curl_demo_first-falback-1.png` | curl_demo.sh - прогон с fallback-эмуляцией |
| `screenshots/curl_demo_first-falback-2.png` | curl_demo.sh - прогон с fallback-эмуляцией |
| `screenshots/docker.png` | Docker Desktop - запущенные контейнеры |
| `screenshots/tests_successful.png` | `./gradlew test` - 50 tests, 0 failures |
