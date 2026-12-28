# Termux ile çalıştırma

Sunucu telefonda Termux içinde, dışarıya Cloudflare tüneliyle HTTPS olarak açılır. Sunucu yalnızca `127.0.0.1` dinler.

## Kurulum
1. **F-Droid**'den Termux kurun (Play Store sürümünü kullanmayın).
2. Termux'ta:
```
pkg install -y git
git clone -b termux https://github.com/hasanhasankaya53-del/Android-Phone-Control-MCP.git
cd Android-Phone-Control-MCP
bash setup.sh
bash start.sh
```
Depo özelse `git clone` kullanıcı adı ve erişim anahtarı (token) ister.

3. Ekrandaki adresi ve eşleştirme kodunu telefon uygulamasına girip **Eşleştir** deyin.
4. Claude ve ChatGPT'ye `ADRES/mcp` ekleyin. Giriş kodları: `cat server/.env`. Kodlar ekrandayken AI oturumunu kapalı tutun.

Telefon uygulamasının Termux'u engelleyen güncel APK'sını kullanın.

## Geçici ve kalıcı adres
- **Geçici (varsayılan):** `trycloudflare.com` adresi her başlatmada değişir. Telefonu yeniden eşleştirmeniz ve iki bağlayıcıyı yeniden eklemeniz gerekir. Cloudflare bunu yalnızca deneme için önerir.
- **Kalıcı:** Cloudflare hesabı ve kendi alan adınız gerekir. Panelde bir tünel oluşturup hizmeti `http://127.0.0.1:3000` yapın; `server/.env` içine `PUBLIC_URL` ve `TUNNEL_TOKEN` yazın. İlk eşleştirme `bash start.sh pair`, sonrası `bash start.sh`.

## Uzaktan erişim şartları
- Geçerli sertifikalı HTTPS. Claude ve ChatGPT kendi bulutlarından bağlanır; `localhost` veya ev ağı adresi çalışmaz. Modemde port açmayın.
- Her istemci kendi koduyla OAuth girişi yapar; telefon ayrı bir eşleştirme koduyla bağlanır.
- ChatGPT'de özel MCP desteği plana bağlıdır ve yazma işlemleri kısıtlı olabilir.
- Erişimi iptal: `.env` içinde `TOKEN_GENERATION` değerini artırıp yeniden başlatın.

## Uyku ve bağlantı kopması
- `start.sh` wake-lock alır. Ayrıca MIUI'de **Termux** ve **Telefon Kontrol MCP** için pil tasarrufu "Kısıtlama yok", "Otomatik başlatma" açık olsun; Termux'u son uygulamalarda kilitleyin.
- Android 12+ arka plandaki alt süreçleri sonlandırabilir ("signal 9"). Wake-lock bunu garanti olarak engellemez.
- Ekran kilitliyken ekran görüntüsü siyah gelebilir ve dokunma çalışmayabilir.
- İnternet kesilirse telefon uygulaması yeniden dener; komutlar "çevrimdışı" veya zaman aşımı hatası verir. Sonucu bilinmeyen komutu tekrarlamadan önce ekran görüntüsü alın.
- Sunucu kapanırsa mesajlar silinir. Tünel veya sunucu kapanırsa `bash start.sh` komutunu yeniden çalıştırın; telefon yeniden açılınca otomatik başlamaz.

## Yerel kontrol
`curl http://127.0.0.1:3000/health` → `{"ok":true}`. Tünelsiz deneme: `bash start.sh local` (telefon uygulaması HTTPS istediği için bu modda bağlanamaz).

## Test durumu
Linux x86_64 üzerinde denendi: sunucu testleri, `start.sh local`, sahte `cloudflared` ile adres okuma.
**Denenmedi:** gerçek Termux/ARM64, `setup.sh`, gerçek Cloudflare tüneli, telefon eşleştirme, Claude ve ChatGPT bağlantısı.
