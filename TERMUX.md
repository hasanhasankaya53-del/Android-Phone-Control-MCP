# Termux ile çalıştırma (Xiaomi Redmi 12C / Android 13 / ARM64)

Sunucu telefonda Termux içinde çalışır; dışarıya Cloudflare tüneliyle HTTPS açılır.  
Sunucu yalnızca `127.0.0.1` dinler. Mevcut Android APK ve MCP sunucu kodu bozulmaz; Claude ve ChatGPT aynı OAuth + cihaz eşleştirme modeliyle bağlanır.

## Kurulum

1. **F-Droid** Termux kurun (Play Store kullanmayın).
2. Termux’ta:
```bash
pkg install -y git
git clone -b termux https://github.com/hasanhasankaya53-del/Android-Phone-Control-MCP.git
cd Android-Phone-Control-MCP
bash setup.sh
bash start.sh
```

3. Ekrandaki **eşleştirme kodunu** telefon uygulamasına girip Eşleştir deyin.
4. Claude / ChatGPT’ye `ADRES/mcp` ekleyin. Giriş kodları: `cat server/.env`

### Komutlar

| Komut | Açıklama |
|-------|----------|
| `bash setup.sh` | Paket + npm + `.env` |
| `bash start.sh` | Geçici veya kalıcı tünel; her seferinde 10 dk tek kullanımlık eşleştirme kodu |
| `bash start.sh local` | Tünelsiz yerel test |
| `bash start.sh pair` | `start.sh` ile aynı (kalıcı tünelde de kod üretir) |
| `bash stop.sh` | Sunucu + tünel durdur |

## Eşleştirme (PAIR_CODE)

- Her `start.sh` (local hariç) **yeni, tek kullanımlık** kod üretir; ~10 dakika geçerlidir.
- Bir kez kullanıldıktan sonra aynı süreçte tekrar kullanılamaz.
- **Mevcut cihaz jetonu** (daha önce eşleşmiş telefon) sunucu yeniden başlasa bile geçerlidir; yeniden eşleştirme gerekmez.
- Jeton kaybı veya yeni telefon: sunucuyu yeniden başlatın, yeni kodu kullanın.
- Kod uzunluğu 32 hex karakter; sunucu tarafında tek kullanımlık + süre + rate limit ile korunur.

## Geçici / kalıcı tünel

- **Geçici:** `TUNNEL_TOKEN` yok → trycloudflare adresi her start’ta değişir.
- **Kalıcı:** `server/.env` içine `PUBLIC_URL=https://...` ve `TUNNEL_TOKEN=...` yazın. Cloudflare panelinde tünel hizmeti `http://127.0.0.1:3000` olmalı.

## Güvenlik

- Dinleme: `HOST=127.0.0.1`
- Claude / ChatGPT ayrı kodlar + OAuth
- Telefon: tek kullanımlık PAIR_CODE
- Hassas metin reddi (şifre, OTP, kart benzeri)
- İptal: `TOKEN_GENERATION` artırıp yeniden başlatın
- `.env` → `chmod 600`, git’e eklenmez

## MIUI / uyku

- start.sh wake-lock alır
- Termux + uygulama: pil tasarrufu = Kısıtlama yok, otomatik başlatma açık, son uygulamalarda kilit
- Ekran kilitliyken ekran görüntüsü siyah / dokunma çalışmayabilir

## Sağlık kontrolü

```bash
curl http://127.0.0.1:3000/health   # {"ok":true}
# Tünel açıkken:
curl https://SIZIN-ADRES/health
```

## Test durumu

**Sandbox / kod incelemesi ile doğrulanan:**
- PAIR_CODE her non-local start’ta üretilir; 10 dk / tek kullanımlık mantık
- Kalıcı tünelde yeniden başlatmada yeniden eşleştirme mümkün
- Mevcut device token’ların generation/secret ile ayakta kalması
- start.sh / stop.sh PID dosyası + pgrep yedek süreç yönetimi
- /health endpoint

**Gerçek cihazda (Redmi 12C ARM64) henüz test edilmedi:**
- `pkg install nodejs-lts cloudflared` (Termux paketleri)
- Gerçek Cloudflare geçici ve kalıcı tünel
- Telefon APK eşleştirme ve komut kuyruğu
- Claude / ChatGPT bağlantısı
- MIUI arka plan kısıtları

Önce `bash start.sh local` ile yerel `/health` doğrulayın; sonra tünel + eşleştirme deneyin.
