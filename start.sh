#!/usr/bin/env bash
# bash start.sh        geçici veya kalıcı tünel ile başlat (her başlatmada 10 dk eşleştirme penceresi)
# bash start.sh pair   kalıcı tünelde açıkça yeni eşleştirme kodu üret (start ile aynı davranış)
# bash start.sh local  tünelsiz, yalnızca bu cihazdan (test)
set -euo pipefail
cd "$(dirname "$0")"
MODE="${1:-}"
[ -f server/.env ] || { echo "Önce bash setup.sh çalıştırın."; exit 1; }
set -a; . server/.env; set +a
export PORT="${PORT:-3000}" HOST=127.0.0.1
LOCAL="http://127.0.0.1:$PORT"
LOG="${TMPDIR:-/tmp}/cloudflared-mcp.log"
PIDDIR="${TMPDIR:-/tmp}/mcp-phone-control"
mkdir -p "$PIDDIR"
PIDS=()

cleanup() {
  for pid in "${PIDS[@]:-}"; do
    kill "$pid" 2>/dev/null || true
  done
  rm -f "$PIDDIR/node.pid" "$PIDDIR/tunnel.pid" 2>/dev/null || true
  command -v termux-wake-unlock >/dev/null 2>&1 && termux-wake-unlock || true
}
trap cleanup EXIT
trap 'exit 130' INT TERM

# Zaten çalışıyor mu?
if curl -fs --max-time 2 "$LOCAL/health" >/dev/null 2>&1; then
  echo "Port $PORT zaten kullanımda (sunucu açık olabilir). Durdurmak için: bash stop.sh"
  exit 1
fi
# Eski PID dosyalarını temizle
rm -f "$PIDDIR/node.pid" "$PIDDIR/tunnel.pid" 2>/dev/null || true

command -v termux-wake-lock >/dev/null 2>&1 && termux-wake-lock || true

# --- Tünel ve PAIR_CODE ---
# Her non-local başlatmada tek kullanımlık eşleştirme kodu üretilir (10 dk pencere).
# Mevcut cihaz jetonları (device token) yeniden başlatmada geçerliliğini korur;
# PAIR_CODE yalnızca yeni eşleştirme / jeton kaybı içindir.
PAIR_CODE=""
if [ "$MODE" = local ]; then
  export PUBLIC_URL="$LOCAL"
  # local modda eşleştirme kodu yok (HTTPS yok, telefon bağlanamaz)
elif [ -n "${TUNNEL_TOKEN:-}" ]; then
  # Kalıcı tünel
  [[ "${PUBLIC_URL:-}" == https://* ]] || { echo "Kalıcı tünel için PUBLIC_URL=https://... gerekli (server/.env)."; exit 1; }
  cloudflared tunnel --no-autoupdate run >"$LOG" 2>&1 &
  PIDS+=($!)
  echo $! > "$PIDDIR/tunnel.pid"
  PAIR_CODE="$(openssl rand -hex 16)"
else
  # Geçici tünel (trycloudflare)
  cloudflared tunnel --no-autoupdate --url "$LOCAL" >"$LOG" 2>&1 &
  PIDS+=($!)
  echo $! > "$PIDDIR/tunnel.pid"
  PUBLIC_URL=""
  for _ in $(seq 1 45); do
    PUBLIC_URL="$(grep -oE 'https://[a-z0-9-]+\.trycloudflare\.com' "$LOG" 2>/dev/null | grep -v '//api\.' | head -n1 || true)"
    [ -n "$PUBLIC_URL" ] && break
    kill -0 "${PIDS[0]}" 2>/dev/null || break
    sleep 1
  done
  [ -n "$PUBLIC_URL" ] || { echo "Tünel adresi alınamadı. Günlük: $LOG"; tail -n 8 "$LOG" 2>/dev/null || true; exit 1; }
  export PUBLIC_URL
  PAIR_CODE="$(openssl rand -hex 16)"
fi
export PAIR_CODE

# --- Node sunucusu ---
(cd server && exec node src/main.js) &
PIDS+=($!)
echo $! > "$PIDDIR/node.pid"

ok=""
for _ in $(seq 1 30); do
  if curl -fs --max-time 2 "$LOCAL/health" >/dev/null 2>&1; then
    ok=1
    break
  fi
  # Süreç öldü mü?
  if ! kill -0 "${PIDS[-1]}" 2>/dev/null; then
    echo "Sunucu süreci beklenmedik şekilde kapandı."
    exit 1
  fi
  sleep 1
done
[ -n "$ok" ] || { echo "Sunucu /health yanıtı vermedi (30s)."; exit 1; }
echo "Yerel kontrol: $LOCAL/health → tamam"

if [ "$MODE" != local ]; then
  echo "MCP adresi: $PUBLIC_URL/mcp"
  if curl -fs --retry 6 --retry-delay 2 --retry-all-errors --max-time 8 "$PUBLIC_URL/health" >/dev/null 2>&1; then
    echo "Dış adres kontrolü: tamam"
  else
    echo "UYARI: Dış adres henüz yanıt vermiyor; biraz bekleyip tarayıcıda $PUBLIC_URL/health deneyin."
  fi
  if [ -n "$PAIR_CODE" ]; then
    echo ""
    echo "============================================"
    echo " Eşleştirme kodu (tek kullanımlık, ~10 dk):"
    echo "   $PAIR_CODE"
    echo "============================================"
    echo "Telefon uygulamasına bu kodu girin."
    echo "Mevcut jetonu olan telefon yeniden eşleşmeden bağlanır."
    echo "Yeniden eşleştirmek için sunucuyu yeniden başlatmanız yeterli"
    echo "(her start yeni kod üretir; eski jetonlar geçerlidir)."
  fi
fi
echo ""
echo "Durdurmak: Ctrl+C  veya  başka oturumda: bash stop.sh"
# İlk ölen çocuk sürecini bekle
wait -n || true
echo "Sunucu veya tünel kapandı."
