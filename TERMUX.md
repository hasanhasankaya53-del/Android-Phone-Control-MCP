# Termux ile çalıştırma (Xiaomi Redmi 12C / Android 13 / ARM64)

Sunucu telefonda Termux içinde çalışır; dışarıya Cloudflare tüneliyle HTTPS olarak açılır.  
Sunucu yalnızca `127.0.0.1` dinler (güvenli yerel bağlama). Mevcut Android APK ve MCP sunucu kodu bozulmaz; Claude ve ChatGPT aynı güvenli OAuth + cihaz eşleştirme modeliyle bağlanır.

## Kurulum

1. **F-Droid**'den Termux kurun (Play Store sürümünü kullanmayın).
2. Termux'ta:
```bash
pkg install -y git
git clone -b termux https://github.com/hasanhasankaya53-del/Android-Phone-Control-MCP.git
cd Android-Phone-Control-MCP
bash setup.sh
bash start.sh
```
Depo özelse `git clone` kullanıcı adı ve erişim anahtarı (token) ister.

3. Ekrandaki adresi ve eşleştirme kodunu telefon uygulamasına girip **Eşleştir** deyin.
4. Claude ve ChatGPT'ye `ADRES/mcp` ekleyin. Giriş kodları:
```bash
cat server/.env
```
Kodlar ekrandayken AI oturumunu kapalı tutun.

Telefon uygulamasının Termux'u engelleyen güncel APK'sını kullanın.

### Hızlı komutlar
| Komut | Açıklama |
|-------|----------|
| `bash setup.sh` | Paket + bağımlılık kurulumu, `.env` oluşturma |
| `bash start.sh` | Geçici tünel veya kalıcı tünel ile başlat |
| `bash start.sh local` | Tünelsiz, yalnızca yerel test |
| `bash start.sh pair` | Kalıcı tünelde yeni eşleştirme kodu üret |
| `bash stop.sh` | Sunucu + tüneli durdur, wake-lock bırak |

## Geçici ve kalıcı adres

- **Geçici (varsayılan):** `trycloudflare.com` adresi her başlatmada değişir. Telefonu yeniden eşleştirmeniz ve iki bağlayıcıyı yeniden eklemeniz gerekir. Cloudflare bunu yalnızca deneme için önerir.
- **Kalıcı:** Cloudflare hesabı ve kendi alan adınız gerekir. Panelde bir tünel oluşturup hizmeti `http://127.0.0.1:3000` yapın; `server/.env` içine `PUBLIC_URL` ve `TUNNEL_TOKEN` yazın. İlk eşleştirme `bash start.sh pair`, sonrası `bash start.sh`.

## Güvenlik özeti

- Sunucu `HOST=127.0.0.1` ile yalnızca yerel dinler; tünel dışarı açar.
- Claude ve ChatGPT ayrı `CLAUDE_CODE` / `CHATGPT_CODE` ile OAuth girişi yapar.
- Telefon ayrı, tek kullanımlık `PAIR_CODE` ile eşleşir (10 dk pencere).
- Hassas metin (şifre, OTP, kart numarası benzeri) sunucu tarafında reddedilir.
- Erişimi iptal: `.env` içinde `TOKEN_GENERATION` değerini artırıp yeniden başlatın.
- `.env` dosyası `chmod 600` ile oluşturulur; git'e eklenmez.

## Uzaktan erişim şartları

- Geçerli sertifikalı HTTPS. Claude ve ChatGPT kendi bulutlarından bağlanır; `localhost` veya ev ağı adresi çalışmaz. Modemde port açmayın.
- ChatGPT'de özel MCP desteği plana bağlıdır ve yazma işlemleri kısıtlı olabilir.

## Uyku ve bağlantı kopması (Redmi / MIUI)

- `start.sh` wake-lock alır. Ayrıca:
  - Ayarlar → Uygulamalar → Termux / Telefon Kontrol MCP → Pil tasarrufu = **Kısıtlama yok**
  - Otomatik başlatma açık olsun
  - Son uygulamalarda kilitleyin
- Android 12+ arka plandaki alt süreçleri sonlandırabilir ("signal 9"). Wake-lock bunu garanti olarak engellemez.
- Ekran kilitliyken ekran görüntüsü siyah gelebilir ve dokunma çalışmayabilir.
- İnternet kesilirse telefon uygulaması yeniden dener; komutlar "çevrimdışı" veya zaman aşımı hatası verir. Sonucu bilinmeyen komutu tekrarlamadan önce ekran görüntüsü alın.
- Sunucu kapanırsa mesajlar silinir. Tünel veya sunucu kapanırsa `bash start.sh` komutunu yeniden çalıştırın; telefon yeniden açılınca otomatik başlamaz.

## Yerel sağlık kontrolü

```bash
curl http://127.0.0.1:3000/health
# Beklenen: {"ok":true}
```

Tünelsiz deneme: `bash start.sh local`  
(Telefon uygulaması HTTPS istediği için bu modda bağlanamaz; sadece sunucu testi içindir.)

## Test durumu (bu dal)

**Yapılan / doğrulanan (sandbox / Linux x86_64):**
- `setup.sh` / `start.sh` / `stop.sh` betik sözdizimi
- `main.js` HOST=127.0.0.1 dinleme
- `/health` endpoint'i kod incelemesi
- OAuth + cihaz eşleştirme mantığı (mevcut app.js korunmuştur)

**Gerçek cihazda (Xiaomi Redmi 12C, Android 13, ARM64) henüz test edilmedi:**
- `pkg install nodejs-lts cloudflared` başarısı
- Gerçek Cloudflare geçici / kalıcı tünel
- Telefon APK eşleştirme ve komut kuyruğu
- Claude / ChatGPT MCP bağlantısı
- MIUI pil kısıtlamaları ve wake-lock davranışı
- Uzun süreli arka plan çalışması

Henüz gerçek cihazda doğrulanmamış özellikleri "çalışıyor" diye sunmayın. Önce `bash start.sh local` ile `/health` kontrolü yapın, sonra tünel + eşleştirme adımlarını deneyin.
