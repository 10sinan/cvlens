#!/usr/bin/env bash
# Çalışan CVLens konteynerine duman testi (smoke test).
# Kullanım: scripts/docker-smoke-test.sh [temel-adres]   (varsayılan http://localhost:8080)
set -euo pipefail

BASE_URL="${1:-http://localhost:8080}"
JAR=$(mktemp)
trap 'rm -f "$JAR"' EXIT
fail() { echo "❌ $*" >&2; exit 1; }

echo "1) /health"
health=$(curl -fsS --max-time 10 "$BASE_URL/health") || fail "/health yanıt vermedi"
echo "   $health"
grep -q '"status":"UP"' <<<"$health" || fail "/health UP dönmedi"

echo "2) Kayıt, giriş ve ana sayfa (Thymeleaf + Spring Security)"
fetch() { curl -fsS --max-time 30 -b "$JAR" -c "$JAR" "$@"; }
# Sayfadaki formun CSRF belirteci; onsuz POST istekleri reddedilir.
# Sayfa önce tümüyle indirilir: doğrudan "curl | grep -m1" yazılırsa grep erken kapanınca curl ara sıra hata verir.
csrf() {
  local page
  page=$(fetch "$BASE_URL$1") || return 1
  grep -m1 -oE 'name="_csrf" value="[^"]+"' <<<"$page" | sed -E 's/.*value="([^"]+)"/\1/'
}
code=$(curl -s -o /dev/null -w '%{http_code}' --max-time 10 "$BASE_URL/")
[ "$code" = 302 ] || fail "Girişsiz ana sayfa 302 yerine $code döndü"
email="duman-$(date +%s)-$RANDOM@example.com"
password="duman-$RANDOM-$RANDOM"
token=$(csrf /register) || fail "Kayıt sayfası açılmadı"
fetch -o /dev/null "$BASE_URL/register" --data-urlencode "_csrf=$token" --data-urlencode 'fullName=Duman Testi' \
  --data-urlencode "email=$email" --data-urlencode "password=$password" || fail "Kayıt başarısız"
token=$(csrf /login) || fail "Giriş sayfası açılmadı"
fetch -o /dev/null "$BASE_URL/login" --data-urlencode "_csrf=$token" --data-urlencode "username=$email" \
  --data-urlencode "password=$password" || fail "Giriş başarısız"
home=$(fetch "$BASE_URL/") || fail "Ana sayfa açılmadı"
grep -q 'id="analyze-form"' <<<"$home" || fail "Analiz formu bulunamadı"

echo "3) Analiz (Service + JPA/H2 + şablon)"
# Geçmişteki saat Türkiye saati olmalı (konteyner varsayılanı UTC'dir). Dakika dönebilir diye önce ve sonra ölçülür.
istanbul_now() { TZ=Europe/Istanbul date '+%d.%m.%Y %H:%M'; }
before=$(istanbul_now)
token=$(csrf /) || fail "CSRF belirteci bulunamadı"
result=$(fetch "$BASE_URL/analyze" --data-urlencode "_csrf=$token" \
  --data-urlencode 'cvText=Java Spring Boot SQL' \
  --data-urlencode 'jobDescriptionText=Java Spring Boot Docker Kubernetes') || fail "/analyze başarısız"
score=$(grep -oE 'id="match-score">[0-9]+' <<<"$result" | grep -oE '[0-9]+$') || fail "Uyum puanı bulunamadı"
echo "   uyum puanı: %$score"
# İlan 4 beceri ister (java, spring boot, docker, kubernetes); CV'de ilk ikisi var.
[ "$score" = "50" ] || fail "Beklenen uyum puanı %50, gelen %$score"
after=$(istanbul_now)
grep -q 'id="history-table"' <<<"$result" || fail "Analiz geçmişe kaydedilmedi"
# En yeni analiz tablonun ilk satırıdır.
shown=$(grep -m1 -oE '<td>[0-9]{2}\.[0-9]{2}\.[0-9]{4} [0-9]{2}:[0-9]{2}</td>' <<<"$result" | sed -E 's/<[^>]+>//g') || fail "Analiz tarihi bulunamadı"
echo "   analiz saati: $shown"
[ "$shown" = "$before" ] || [ "$shown" = "$after" ] || fail "Beklenen saat $after (Türkiye), gelen $shown"

echo "✅ Duman testi geçti: $BASE_URL"
