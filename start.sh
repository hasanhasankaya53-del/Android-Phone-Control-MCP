#!/usr/bin/env bash
# bash start.sh        geçici HTTPS adresiyle (ya da .env'de kalıcı tünel varsa onunla)
# bash start.sh pair   kalıcı tünelde telefonu eşleştirmek için
# bash start.sh local  tünelsiz, yalnızca bu cihazdan (test)
set -euo pipefail
cd "$(dirname "$0")"
MODE="${1:-}"
[ -f server/.env ] || { echo "Önce bash setup.sh çalıştırın."; exit 1; }
set -a; . server/.env; set +a
export PORT="${PORT:-3000}" HOST=127.0.0.1
LOCAL="http://127.0.0.1:$PORT"
LOG="${TMPDIR:-/tmp}/cloudflared-mcp.log"
PIDS=()
cleanup() {
  [ ${#PIDS[@]} -eq 0 ] || kill "${PIDS[@]}" 2>/dev/null || true
  command -v termux-wake-unlock >/dev/null && termux-wake-unlock || true
}
trap cleanup EXIT
trap 'exit 130' INT TERM

if curl -fs --max-time 3 "$LOCAL/health" >/dev/null 2>&1; then
  echo "Port $PORT zaten kullanımda (sunucu açık olabilir)."; exit 1
fi
command -v termux-wake-lock >/dev/null && termux-wake-lock || true

PAIR_CODE=""
if [ "$MODE" = local ]; then
  export PUBLIC_URL="$LOCAL"
elif [ -n "${TUNNEL_TOKEN:-}" ]; then
  [[ "${PUBLIC_URL:-}" == https://* ]] || { echo "Kalıcı tünel için PUBLIC_URL=https://... gerekli."; exit 1; }
  cloudflared tunnel --no-autoupdate run >"$LOG" 2>&1 &
  PIDS+=($!)
  [ "$MODE" != pair ] || PAIR_CODE="$(openssl rand -hex 8)"
else
  cloudflared tunnel --no-autoupdate --url "$LOCAL" >"$LOG" 2>&1 &
  PIDS+=($!)
  PUBLIC_URL=""
  for _ in $(seq 1 45); do
    PUBLIC_URL="$(grep -oE 'https://[a-z0-9-]+\.trycloudflare\.com' "$LOG" | grep -v '//api\.' | head -n1 || true)"
    [ -n "$PUBLIC_URL" ] && break
    kill -0 "${PIDS[0]}" 2>/dev/null || break
    sleep 1
  done
  [ -n "$PUBLIC_URL" ] || { echo "Tünel adresi alınamadı. Günlük: $LOG"; tail -n 5 "$LOG"; exit 1; }
  export PUBLIC_URL
  PAIR_CODE="$(openssl rand -hex 8)"
fi
export PAIR_CODE

(cd server && exec node src/main.js) &
PIDS+=($!)
ok=""
for _ in $(seq 1 30); do
  curl -fs --max-time 3 "$LOCAL/health" >/dev/null 2>&1 && { ok=1; break; }
  sleep 1
done
[ -n "$ok" ] || { echo "Sunucu /health yanıtı vermedi."; exit 1; }
echo "Yerel kontrol: $LOCAL/health tamam"
if [ "$MODE" != local ]; then
  echo "MCP adresi: $PUBLIC_URL/mcp"
  if curl -fs --retry 8 --retry-delay 3 --retry-all-errors --max-time 10 "$PUBLIC_URL/health" >/dev/null 2>&1; then
    echo "Dış adres kontrolü: tamam"
  else
    echo "UYARI: Dış adres henüz yanıt vermiyor; tarayıcıda $PUBLIC_URL/health deneyin."
  fi
  [ -z "$PAIR_CODE" ] || echo "Eşleştirme kodu (tek kullanımlık, 10 dk): $PAIR_CODE"
fi
echo "Durdurmak için Ctrl+C"
wait -n || true
echo "Sunucu veya tünel kapandı."
