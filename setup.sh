#!/usr/bin/env bash
# Termux (F-Droid) kurulumu — Xiaomi Redmi 12C / Android 13 / ARM64.
# Tekrar çalıştırmak güvenlidir; mevcut server/.env korunur.
set -euo pipefail
cd "$(dirname "$0")"

command -v pkg >/dev/null || { echo "Bu betik yalnızca Termux (F-Droid) içindir. Play Store sürümünü kullanmayın."; exit 1; }

echo "==> Mimari: $(uname -m)"
echo "==> Paket listesi güncelleniyor..."
pkg update -y

echo "==> Gerekli paketler kuruluyor..."
pkg install -y nodejs-lts cloudflared curl openssl-tool

echo "==> Sürümler:"
node -v || { echo "HATA: node bulunamadı"; exit 1; }
npm -v || { echo "HATA: npm bulunamadı"; exit 1; }
cloudflared --version 2>/dev/null || cloudflared -v 2>/dev/null || echo "UYARI: cloudflared sürümü okunamadı (kurulum yine de denenmiş olabilir)"
openssl version 2>/dev/null || true

echo "==> Sunucu bağımlılıkları (server/) yükleniyor..."
(cd server && npm install --omit=dev --no-audit --no-fund)

if [ ! -f server/.env ]; then
  umask 077
  cat > server/.env <<ENV
# Güvenlik: Bu dosyayı asla paylaşmayın / git'e eklemeyin.
SERVER_SECRET=$(openssl rand -hex 32)
CLAUDE_CODE=$(openssl rand -hex 16)
CHATGPT_CODE=$(openssl rand -hex 16)
TOKEN_GENERATION=1
PORT=3000
HOST=127.0.0.1
# PAIR_WINDOW_MS=600000
# Kalıcı tünel (isteğe bağlı, bkz. TERMUX.md):
# PUBLIC_URL=https://mcp.alanadiniz.com
# TUNNEL_TOKEN=
ENV
  chmod 600 server/.env
  echo "Yeni server/.env oluşturuldu (izinler 600)."
else
  echo "Mevcut server/.env korundu."
  # HOST yoksa ekle (eski .env uyumu)
  grep -q '^HOST=' server/.env 2>/dev/null || echo 'HOST=127.0.0.1' >> server/.env
fi

chmod +x setup.sh start.sh stop.sh 2>/dev/null || true

echo
echo "Kurulum bitti."
echo "  Başlat:  bash start.sh"
echo "  Durdur:  bash stop.sh"
echo "  Kodlar:  cat server/.env"
echo "server/.env dosyasını paylaşmayın."
echo
echo "Not (Redmi / MIUI): Termux ve telefon kontrol uygulaması için"
echo "  Ayarlar > Uygulamalar > Pil tasarrufu = Kısıtlama yok"
echo "  Otomatik başlatma açık; son uygulamalarda kilitleyin."
