# Play Store'ga chiqarish tayyorgarligi — umumiy ro'yxat

Holat belgilari: ✅ tayyor / ⚠️ qisman / ❌ hali yo'q

## 1. Hujjatlar (shu papka)

- ✅ `PRIVACY_POLICY.md` — **tayyor va ommaga ochiq**:
  `https://ilxomjon-bit.github.io/Oraql/` (jonli ekani tasdiqlangan).
  Shu manzilni Play Console'ning "Privacy policy" maydoniga qo'yish
  kifoya.
- ✅ `accessibility-service-declaration.md` — forma uchun matn tayyor,
  lekin **demo video hali yozilmagan**.
- ✅ `permissions-justification.md` — SEND_SMS bilan bog'liq rad etilish
  xavfi endi yo'q: SEND_SMS ruxsati manifestdan olib tashlandi (pastga
  qarang).
- ✅ `data-safety-form.md` — Play Console'dagi Data Safety savollariga
  javoblar.

## 2. Manifest va build konfiguratsiyasi

- ✅ `targetSdk = 34` — Play'ning joriy minimal talabiga mos (2024-2025
  siyosati bo'yicha).
- ✅ **Release signing config tayyor** — `keystore/upload-keystore.jks`
  yaratildi, `keystore.properties` (git'ga tushmaydi) orqali
  `app/build.gradle.kts`dagi `signingConfigs.release`ga ulandi.
  `./gradlew :app:assembleRelease` muvaffaqiyatli imzolangan APK beradi
  (tasdiqlangan: `apksigner verify`). **MUHIM:** bu keystore'dagi parol
  sinov suhbatida yozilgan, shuning uchun haqiqiy ommaviy relizdan oldin
  keystore'ni (yoki hech bo'lmasa parolni) yangilab, faylni faqat o'zingiz
  saqlang — Play bitta ilova uchun bitta imzoni talab qiladi, shu bois
  buni birinchi yuklashdan OLDIN hal qilish kerak.
- ❌ **ProGuard/R8 qoidalari tekshirilmagan** — `isMinifyEnabled = false`
  turibdi; relizda `true` qilish tavsiya etiladi, lekin Room/OkHttp/Vosk
  uchun `proguard-rules.pro`da saqlash (`keep`) qoidalari yozilishi kerak
  (aks holda refleksiya ishlatuvchi kutubxonalar relizda qulab tushishi
  mumkin).
- ⚠️ `versionCode = 1`, `versionName = "0.1.0"` — birinchi yuklash uchun
  yetarli, lekin har bir keyingi yuklashda `versionCode` oshirilishi shart
  (Play Console buni avtomatik tekshiradi).
- ✅ `android:allowBackup="false"` — maxfiylik nuqtai nazaridan to'g'ri
  tanlov (shifrlangan kalitlar/ovoz profili zaxiraga tushib qolmasligi
  uchun).

## 3. Do'kon ro'yxati (Store Listing) uchun kerak bo'ladigan materiallar

- ✅ Ilova nomi — `Oraql` (`store-listing-copy.md`da asoslanishi bilan).
- ✅ Qisqa tavsif (74/80 belgi) va to'liq tavsif (o'zbek tilida) —
  `docs/play-store/store-listing-copy.md`.
- ✅ Feature graphic (1024×500) — `assets/feature-graphic.png`.
- ✅ Ilova ikonkasi (512×512, alfa-kanalsiz PNG) —
  `assets/icon-512.png`. (Ilova ichidagi `ic_launcher` ham shu uslubda —
  ikkalasi bir xil ranglar palitrasida.)
- ❌ **Kamida 2 ta ekran surati (screenshot)** — bu sandbox muhitida
  haqiqiy Android qurilma/emulyator yo'qligi uchun **hali
  tayyorlanmagan**. Haqiqiy qurilmada ilovani ishga tushirib, kamida 2-8
  ta skrinshot olish kerak (6-bandda qo'lda sinov bilan birga bajarsa
  bo'ladi).
- ❌ Content rating anketasi (Play Console'da to'ldiriladi — ilova
  zo'ravonlik/kattalar kontenti bo'lmagani uchun past reyting kutiladi)
- ❌ Target audience va "Families" deklaratsiyasi (13 yoshdan kichiklarga
  qaratilmaganini belgilash)

## 4. Texnik tekshiruvlar (relizdan oldin)

- ✅ Loyiha `./gradlew assembleDebug` orqali muvaffaqiyatli quriladi
  (shu suhbatda tasdiqlangan).
- ✅ `ActionParserTest` — 16/16 test o'tgan.
- ❌ **Instrumentatsiya (UI) testlari yo'q** — `androidTest` papkasi hali
  yaratilmagan.
- ❌ **Haqiqiy qurilmada sinov o'tkazilmagan** — bu suhbat faqat
  kompilyatsiyani tasdiqladi, mikrofon/AccessibilityService/wake-word
  kabi funksiyalar haqiqiy telefonda hali tekshirilmagan (sandbox muhitida
  mikrofon yo'q).
- ❌ Vosk (offline STT) bog'liqligi shu muhitda tarmoq cheklovi tufayli
  hali yuklab bo'linmagan — Android Studio'da qayta urinish kerak
  (oldingi xabarga qarang).

## 5. Tavsiya etilgan tartib

1. ✅ Release keystore yaratish va `signingConfigs` qo'shish — **bajarildi**.
2. ✅ SEND_SMS'ni birinchi relizdan olib tashlash — **bajarildi**:
   `Action.SendSms` endi `SmsManager` bilan jim yubormaydi, tizimning SMS
   ilovasini (`ACTION_SENDTO`) oldindan to'ldirilgan holda ochadi;
   SEND_SMS ruxsati manifestdan va runtime so'rovlar ro'yxatidan olib
   tashlandi.
3. Haqiqiy qurilmada to'liq qo'lda sinov (mikrofon, Accessibility,
   kontakt ruxsati, wake-word batareya ta'siri, yangi SMS oqimi).
4. ✅ Maxfiylik siyosati ommaga ochiq joylashtirildi — **bajarildi**:
   https://ilxomjon-bit.github.io/Oraql/
5. Do'kon ro'yxati materiallari — ✅ matn, ikonka va feature graphic
   tayyor; ❌ faqat skrinshotlar qoldi (qurilmada sinov bilan birga).
6. Play Console'da yopiq test (Internal/Closed testing) orqali kichik
   guruhga chiqarish, keyin ochiq relizga o'tish.
