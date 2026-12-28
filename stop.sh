#!/usr/bin/env bash
# Termux: çalışan MCP sunucusunu ve tüneli durdurur.
set -euo pipefail
cd "$(dirname "$0")"
PORT="${PORT:-3000}"
if [ -f server/.env ]; then
  set -a; . server/.env; set +a
  PORT="${PORT:-3000}"
fi
PIDDIR="${TMPDIR:-/tmp}/mcp-phone-control"
LOCAL="http://127.0.0.1:${PORT}"

echo "Port $PORT üzerindeki süreçler aranıyor..."

killed=0

# 1) PID dosyalarından
for name in node tunnel; do
  f="$PIDDIR/${name}.pid"
  if [ -f "$f" ]; then
    pid=$(cat "$f" 2>/dev/null || true)
    if [ -n "${pid:-}" ] && kill -0 "$pid" 2>/dev/null; then
      kill "$pid" 2>/dev/null && echo "Durduruldu ($name): PID $pid" && killed=1 || true
      # Kısa bekle, gerekirse SIGKILL
      sleep 0.5
      kill -0 "$pid" 2>/dev/null && kill -9 "$pid" 2>/dev/null && echo "Zorla durduruldu ($name): PID $pid" || true
    fi
    rm -f "$f" 2>/dev/null || true
  fi
done

# 2) pgrep yedek (PID dosyası yoksa veya eski süreç)
for pat in "node src/main.js" "cloudflared tunnel"; do
  for pid in $(pgrep -f "$pat" 2>/dev/null || true); do
    if [ -n "$pid" ] && kill -0 "$pid" 2>/dev/null; then
      kill "$pid" 2>/dev/null && echo "Durduruldu (pgrep): PID $pid ($pat)" && killed=1 || true
      sleep 0.3
      kill -0 "$pid" 2>/dev/null && kill -9 "$pid" 2>/dev/null || true
    fi
  done
done

# 3) Port hâlâ dinleniyorsa
if command -v fuser >/dev/null 2>&1; then
  fuser -k "${PORT}/tcp" 2>/dev/null && killed=1 || true
elif command -v lsof >/dev/null 2>&1; then
  for pid in $(lsof -ti:"$PORT" 2>/dev/null || true); do
    kill "$pid" 2>/dev/null && killed=1 || true
  done
fi

command -v termux-wake-unlock >/dev/null 2>&1 && termux-wake-unlock || true
rm -f "$PIDDIR/node.pid" "$PIDDIR/tunnel.pid" 2>/dev/null || true

if [ "$killed" -eq 1 ]; then
  echo "Sunucu ve tünel durduruldu."
else
  echo "Çalışan süreç bulunamadı (zaten kapalı olabilir)."
fi

# Sağlık kontrolü
sleep 0.5
if curl -fs --max-time 2 "$LOCAL/health" >/dev/null 2>&1; then
  echo "UYARI: /health hâlâ yanıt veriyor. Manuel kontrol: curl $LOCAL/health"
  exit 1
else
  echo "Yerel sağlık kontrolü: port boş."
fi
