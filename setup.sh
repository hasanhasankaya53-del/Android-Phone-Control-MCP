#!/usr/bin/env bash
# Termux (F-Droid sürümü) kurulumu. Tekrar çalıştırmak güvenlidir; mevcut .env korunur.
set -euo pipefail
cd "$(dirname "$0")"
command -v pkg >/dev/null || { echo "Bu betik yalnızca Termux içindir."; exit 1; }
pkg update -y
pkg install -y nodejs-lts cloudflared curl openssl-tool
(cd server && npm install --omit=dev --no-audit --no-fund)
if [ ! -f server/.env ]; then
  umask 077
  cat > server/.env <<ENV
SERVER_SECRET=$(openssl rand -hex 32)
CLAUDE_CODE=$(openssl rand -hex 16)
CHATGPT_CODE=$(openssl rand -hex 16)
TOKEN_GENERATION=1
PORT=3000
# Kalıcı adres (isteğe bağlı, bkz. TERMUX.md):
# PUBLIC_URL=https://mcp.alanadiniz.com
# TUNNEL_TOKEN=
ENV
fi
echo
echo "Kurulum bitti. Başlatmak için: bash start.sh"
echo "Bağlantı kodları server/.env içinde. Bu dosyayı paylaşmayın."
