# Telefon (Paper 1.21.11 / Java 21)

Bedrock'taki Telefon modunun Java karşılığı. Uygulamalar: Banka, Market, Maden Sat, Mesaj,
Saat ve Hava, Notlar, İlanlar, Ayarlar. Ana ekran canlıdır (saat, bakiye, mesaj sayısı her saniye yenilenir).

## Jar dosyasını derleme

### Yöntem 1: GitHub Actions (bilgisayara bir şey kurmadan)
1. GitHub'da yeni bir repo aç, bu klasörün tüm içeriğini yükle (`.github` klasörü dahil).
2. Repo > Actions sekmesi > "Build" çalışır (ya da "Run workflow").
3. Bitince çalışmanın altından `Telefon-jar` dosyasını indir, zip'in içinden `Telefon.jar` çıkar.

### Yöntem 2: Bilgisayarda
JDK 21 ve Maven kur, klasörde: `mvn package` -> `target/Telefon.jar`

## Aternos'a kurma
1. Aternos > Eklentiler (Files > plugins klasörü) > `Telefon.jar` yükle.
2. Sunucuyu yeniden başlat.
3. Kendine telefon ver: `/telefon ver` (op gerekir). Telefonu sağ tıkla.

## Tablet ekranı (kaynak paketi)
Sandık görünümü yerine tablet ekranı ve özel uygulama ikonları için kaynak paketi gerekir.
1. Bu klasördeki `Telefon-Pack.zip` dosyası da GitHub reposunda kalsın (repoya yüklediğinde zaten oradadır).
2. Dosyanın indirme linki: `https://github.com/KULLANICI/REPO/raw/main/Telefon-Pack.zip` (KULLANICI ve REPO kısmını kendine göre yaz).
3. Eklentiyi bir kere çalıştır (sunucuyu aç-kapat), `plugins/Telefon/config.yml` dosyası oluşur. Aternos'ta Dosyalar bölümünden aç:
   - `resource-pack-url:` satırına linki yaz
   - `resource-pack-sha1:` satırına `7f423ba176cc60e9fb28fb42822f1c114a867382` yaz
4. Sunucuyu yeniden başlat. Oyuncular girince paketi indirir (kabul etmeyen giremez; istemezsen `resource-pack-required: false` yap).
Link boş kalırsa telefon eski sandık görünümüyle çalışır.

Canlı ekran: Banka, Market, Maden Sat, Mesaj, Saat, İlanlar ve ana ekran her saniye kendini yeniler.

## Telefon tarifi
```
 Demir  Demir  Demir
 Demir  Cam-Panel  Demir
 Demir  Kızıltaş  Demir
```
(Demir = demir külçe)

## Komutlar
- `/telefon` telefonu açar
- `/telefon bakiye`
- `/telefon ver [oyuncu]` (op)
- `/telefon para <oyuncu> <miktar>` (op, eksi değer para düşer)

Not: Mesaj/not/ilan metinleri sohbete yazılır, vazgeçmek için `iptal` yaz.
Fiyatlar `Phone.java` içindeki SELL ve BUY listelerinde.
