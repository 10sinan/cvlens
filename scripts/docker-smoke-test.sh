#!/usr/bin/env bash
# Çalışan CVLens konteynerine duman testi (smoke test).
# Kullanım: scripts/docker-smoke-test.sh [temel-adres]   (varsayılan http://localhost:8080)
set -euo pipefail

BASE_URL="${1:-http://localhost:8080}"
fail() { echo "❌ $*" >&2; exit 1; }

echo "1) /health"
health=$(curl -fsS --max-time 10 "$BASE_URL/health") || fail "/health yanıt vermedi"
echo "   $health"
grep -q '"status":"UP"' <<<"$health" || fail "/health UP dönmedi"

echo "2) Ana sayfa (Thymeleaf)"
home=$(curl -fsS --max-time 10 "$BASE_URL/") || fail "Ana sayfa açılmadı"
grep -q 'id="analyze-form"' <<<"$home" || fail "Analiz formu bulunamadı"

echo "3) Analiz (Service + JPA/H2 + şablon)"
# Geçmişteki saat Türkiye saati olmalı (konteyner varsayılanı UTC'dir). Dakika dönebilir diye önce ve sonra ölçülür.
istanbul_now() { TZ=Europe/Istanbul date '+%d.%m.%Y %H:%M'; }
before=$(istanbul_now)
result=$(curl -fsS --max-time 30 -X POST "$BASE_URL/analyze" \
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
