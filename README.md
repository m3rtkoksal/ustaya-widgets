# ustaya-widgets

Ustaya yönetici paneli için iPhone ve Android ana ekran widget'ları. Panelin "Bugün" sayılarını gösterir; dokununca paneli Brave'de (yoksa varsayılan tarayıcıda) açar.

Gösterilenler: teklifsiz iş, bugünkü paket satışı, toplam üye, bugün açılan iş, bugün üye olan müşteri ve usta, verilen teklif, tamamlanan ve iptal edilen iş.

## Nasıl çalışır

- Uygulamayı ilk açışta panel hesabıyla giriş yapılır (`POST /auth/login`). Yalnız ADMIN ve VIEWER rolleri kabul edilir.
- Şifre saklanmaz. Dönen oturum anahtarı cihazda şifreli tutulur: iOS'ta Keychain (uygulama ve widget aynı grubu paylaşır), Android'de EncryptedSharedPreferences.
- Widget yaklaşık 30 dakikada bir panelin kullandığı uçlardan okur:
  - `GET /admin/jobs/today`: açılan iş, verilen teklif, tamamlanan ve iptal edilen iş, yeni müşteri ve usta
  - `GET /admin/jobs/unquoted?olderThanHours=0`: teklifsiz iş sayısı (`meta.total`)
  - `GET /admin/users?role=CUSTOMER` ve `role=CRAFTSMAN`: toplam üye (`meta.total` toplamı, yöneticiler hariç)
  - `GET /admin/offer-credit-purchases?limit=100`: bugün (İstanbul saatiyle) yapılan paket satışı
- Oturum düşerse (401/403) anahtar silinir, widget "Giriş yap" gösterir. Ağ hatasında son sayılar kalır.
- API adresi `https://api.mika.technology`, panel `https://ustaya-panel.onrender.com/`.

## Android

`android/`: Kotlin, Jetpack Glance. Boyuta göre küçük (teklifsiz iş), geniş (teklifsiz iş + 4 kart) ve büyük (başlık + 6 kart) görünüm.

- Her `main` push'unda GitHub Actions debug APK'yı derler ve `android-latest` sürümüne koyar. Telefondan o sürümdeki `app-debug.apk`'yı indirip kur.
- Yerelde: `gradle -p android assembleDebug` (JDK 17, Android SDK).

## iOS

`ios/`: SwiftUI + WidgetKit, iOS 17+. Xcode projesi XcodeGen ile üretilir:

```sh
brew install xcodegen
cd ios && xcodegen generate && open UstayaPanel.xcodeproj
```

Signing & Capabilities'ten iki hedefte de (UstayaPanel, UstayaWidgetExtension) takımını seç, sonra telefona çalıştır. Keychain Sharing yetkisi `project.yml`'de tanımlı. Widget'a dokununca uygulama açılır ve paneli Brave'de (kuruluysa) ya da varsayılan tarayıcıda açar.

CI her push'ta imzasız simülatör derlemesi yapar.

## Kurallar

- Şifre, oturum anahtarı ya da `.env*` repoya yazılmaz.
- Panelde yeni bir sayı istenirse önce API'de uç canlı olmalı; uç ve alan adları `ustaya-panel/src/api.ts` ile aynı tutulur.
