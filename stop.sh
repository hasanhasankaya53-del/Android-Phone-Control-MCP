#!/usr/bin/env bash
# Termux: çalışan MCP sunucusunu ve tüneli durdurur.
set -euo pipefail
cd "$(dirname "$0")"
PORT="${PORT:-3000}"
if [ -f server/.env ]; then
  set -a; . server/.env; set +a
  PORT="${PORT:-3000}"
fi

echo "Port $PORT üzerindeki süreçler aranıyor..."

# Node sunucusu (main.js)
pids=$(pgrep -f "node src/main.js" 2>/dev/null || true)
# cloudflared
pids="$pids $(pgrep -f "cloudflared tunnel" 2>/dev/null || true)"

killed=0
for pid in $pids; do
  if [ -n "$pid" ] && kill -0 "$pid" 2>/dev/null; then
    kill "$pid" 2>/dev/null && echo "Durduruldu: PID $pid" && killed=1 || true
  fi
done

# Port hâlâ dinleniyorsa zorla
if command -v fuser >/dev/null 2>&1; then
  fuser -k "${PORT}/tcp" 2>/dev/null && killed=1 || true
elif command -v lsof >/dev/null 2>&1; then
  lsof -ti:"$PORT" | xargs -r kill 2>/dev/null && killed=1 || true
fi

command -v termux-wake-unlock >/dev/null 2>&1 && termux-wake-unlock || true

if [ "$killed" -eq 1 ]; then
  echo "Sunucu ve tünel durduruldu."
else
  echo "Çalışan süreç bulunamadı (zaten kapalı olabilir)."
fi

# Sağlık kontrolü
if curl -fs --max-time 2 "http://127.0.0.1:${PORT}/health" >/dev/null 2>&1; then
  echo "UYARI: /health hâlâ yanıt veriyor. Manuel olarak kontrol edin."
  exit 1
else
  echo "Yerel sağlık kontrolü: port boş."
fi
