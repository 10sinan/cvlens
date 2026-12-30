#!/usr/bin/env bash
# Maven wrapper'ın Maven'ı indirmesini sağlar; geçici ağ hatalarında bekleyip yeniden dener.
# Wrapper kendisi yeniden denemez, bu yüzden tek bir ağ hatası bütün CI işini kırıyordu.
# Kullanım: scripts/fetch-maven.sh   (MVNW ve RETRY_WAIT yalnızca denemek içindir)
set -euo pipefail

MVNW="${MVNW:-./mvnw}"
RETRY_WAIT="${RETRY_WAIT:-10}"
ATTEMPTS=5

for attempt in $(seq "$ATTEMPTS"); do
  if "$MVNW" -v; then
    exit 0
  fi
  if [ "$attempt" -lt "$ATTEMPTS" ]; then
    echo "Maven indirilemedi ($attempt/$ATTEMPTS), $((attempt * RETRY_WAIT)) sn sonra yeniden denenecek." >&2
    sleep "$((attempt * RETRY_WAIT))"
  fi
done
echo "❌ Maven $ATTEMPTS denemede indirilemedi." >&2
exit 1
