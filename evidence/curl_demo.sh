#!/usr/bin/env bash
#
# OTP Guard – полный демо-сценарий
# Запускать из корня проекта: bash evidence/curl_demo.sh
# Предусловие: docker compose up -d && java -jar build/libs/instrumental-otp-1.0.0.jar
#

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
cd "$(dirname "$SCRIPT_DIR")"

BASE_URL="http://localhost:8080/api"
ADMIN_PASSWORD="ETDf2sVF!XA9N1JQ"

echo "========================================================"
echo " OTP Guard – демо всех каналов и ролей"
echo " Проект: $(pwd)"
echo "========================================================"
echo ""

# ── Шаг 1: Регистрация пользователя ──────────────────────────
echo "=== Шаг 1: Регистрация пользователя javan ==="
curl -s -X POST "$BASE_URL/register" \
  -H "Content-Type: application/json" \
  -d '{"username":"javan","password":"pass123"}' | python3 -m json.tool
echo ""

# ── Шаг 2: Логин → TOKEN ─────────────────────────────────────
echo "=== Шаг 2: Логин javan, получение TOKEN ==="
LOGIN_RESP=$(curl -s -X POST "$BASE_URL/login" \
  -H "Content-Type: application/json" \
  -d '{"username":"javan","password":"pass123"}')
echo "$LOGIN_RESP" | python3 -m json.tool
TOKEN=$(echo "$LOGIN_RESP" | python3 -c "import sys,json; print(json.load(sys.stdin)['token'])")
echo "TOKEN: ${TOKEN:0:50}..."
echo ""

# ── Шаг 3: Генерация OTP – FILE ──────────────────────────────
echo "=== Шаг 3: Генерация OTP через канал FILE ==="
curl -s -X POST "$BASE_URL/otp/generate" \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer $TOKEN" \
  -d '{"operationId":"demo-file-001","channel":"FILE","destination":"javan"}' \
  | python3 -m json.tool
echo "--- Лог (Code written): ---"
grep "EMULATION\|Code written" logs/otpguard.log | tail -1
echo ""

# ── Шаг 4: Генерация OTP – EMAIL ─────────────────────────────
echo "=== Шаг 4: Генерация OTP через канал EMAIL (эмуляция) ==="
curl -s -X POST "$BASE_URL/otp/generate" \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer $TOKEN" \
  -d '{"operationId":"demo-email-001","channel":"EMAIL","destination":"javan@example.com"}' \
  | python3 -m json.tool
echo "--- Лог (EMAIL EMULATION): ---"
grep "EMAIL EMULATION" logs/otpguard.log | tail -1
echo ""

# ── Шаг 5: Генерация OTP – SMS ───────────────────────────────
echo "=== Шаг 5: Генерация OTP через канал SMS (эмуляция) ==="
curl -s -X POST "$BASE_URL/otp/generate" \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer $TOKEN" \
  -d '{"operationId":"demo-sms-001","channel":"SMS","destination":"+79779876543"}' \
  | python3 -m json.tool
echo "--- Лог (SMS EMULATION): ---"
grep "SMS EMULATION" logs/otpguard.log | tail -1
echo ""

# ── Шаг 6: Генерация OTP – TELEGRAM ──────────────────────────
echo "=== Шаг 6: Генерация OTP через канал TELEGRAM (эмуляция) ==="
curl -s -X POST "$BASE_URL/otp/generate" \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer $TOKEN" \
  -d '{"operationId":"demo-tg-001","channel":"TELEGRAM","destination":"123456789"}' \
  | python3 -m json.tool
echo "--- Лог (TELEGRAM EMULATION): ---"
grep "TELEGRAM EMULATION" logs/otpguard.log | tail -1
echo ""

# ── Шаг 7: Читаем код из guard_otp_codes.txt ─────────────────
echo "=== Шаг 7: Читаем guard_otp_codes.txt (FILE-канал) ==="
cat guard_otp_codes.txt
OTP_CODE=$(grep "account='javan'" guard_otp_codes.txt | tail -1 | awk -F"code=" '{print $2}' | tr -d '[:space:]')
echo "Код для валидации: $OTP_CODE"
echo ""

# ── Шаг 8: Валидация – ожидаем valid:true ────────────────────
echo "=== Шаг 8: Валидация кода – ожидаем valid:true ==="
curl -s -X POST "$BASE_URL/otp/validate" \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer $TOKEN" \
  -d "{\"operationId\":\"demo-file-001\",\"code\":\"$OTP_CODE\"}" \
  | python3 -m json.tool
echo ""

# ── Шаг 9: Повторная валидация – ожидаем valid:false ─────────
echo "=== Шаг 9: Повторная валидация – ожидаем valid:false (код уже USED) ==="
curl -s -X POST "$BASE_URL/otp/validate" \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer $TOKEN" \
  -d "{\"operationId\":\"demo-file-001\",\"code\":\"$OTP_CODE\"}" \
  | python3 -m json.tool
echo ""

# ── Шаг 10: Логин как admin ───────────────────────────────────
echo "=== Шаг 10: Логин как admin ==="
ADMIN_RESP=$(curl -s -X POST "$BASE_URL/login" \
  -H "Content-Type: application/json" \
  -d "{\"username\":\"admin\",\"password\":\"$ADMIN_PASSWORD\"}")
echo "$ADMIN_RESP" | python3 -m json.tool
ADMIN_TOKEN=$(echo "$ADMIN_RESP" | python3 -c "import sys,json; print(json.load(sys.stdin)['token'])")
echo "ADMIN_TOKEN: ${ADMIN_TOKEN:0:50}..."
echo ""

# ── Шаг 11: Admin → GET /api/admin/config ────────────────────
echo "=== Шаг 11: Admin читает /api/admin/config ==="
curl -s "$BASE_URL/admin/config" \
  -H "Authorization: Bearer $ADMIN_TOKEN" | python3 -m json.tool
echo ""

# ── Шаг 12: USER-токен на /api/admin/config → 403 ────────────
echo "=== Шаг 12: USER-токен на /api/admin/config – ожидаем 403 ==="
curl -s "$BASE_URL/admin/config" \
  -H "Authorization: Bearer $TOKEN" | python3 -m json.tool
echo ""

# ── Шаг 13: Регистрация второго ADMIN → 403 ──────────────────
echo "=== Шаг 13: Попытка зарегистрировать второго ADMIN – ожидаем 403 ==="
curl -s -X POST "$BASE_URL/register" \
  -H "Content-Type: application/json" \
  -d '{"username":"admin2","password":"pass123","role":"ADMIN"}' \
  | python3 -m json.tool
echo ""

echo "========================================================"
echo " ВСЕ ПРОВЕРКИ ЗАВЕРШЕНЫ"
echo "========================================================"
