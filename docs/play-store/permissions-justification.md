# Ruxsatlar asoslanishi — Play Console uchun

Google Play ba'zi ruxsatlarni **"cheklangan" (restricted)** deb hisoblaydi
va ularni so'ragan ilovalardan alohida asoslash so'raydi (Play Console >
App content > Permissions declaration). Quyida har bir ruxsat bo'yicha
tayyor javob matnlari.

## RECORD_AUDIO

**Nega kerak:** Ilovaning asosiy printsipi — ovozli boshqaruv. Foydalanuvchi
gapirgan buyruqni matnga aylantirish (`voice/SpeechToText.kt`,
`voice/VoskOfflineRecognizer.kt`) va ixtiyoriy ovoz-tasdiqlash
(`voice/SpeakerVerifier.kt`) uchun ishlatiladi. Faqat foydalanuvchi tugma
bosganda (yoki wake-word'ni ANIQ o'zi yoqqanda) yoziladi — doimiy fonda
yashirincha yozib turish YO'Q.

## SEND_SMS — ✅ YECHILDI: ruxsat olib tashlandi

**Avvalgi holat:** `Action.SendSms` SMS'ni `SmsManager` orqali
to'g'ridan-to'g'ri, jim holda yuborardi — bu `SEND_SMS` runtime ruxsatini
talab qilardi. Google Play SMS ruxsatlarini (SEND_SMS, READ_SMS va h.k.)
2019 yildan beri juda qattiq cheklagan — odatda faqat foydalanuvchining
**standart SMS ilovasi (default SMS handler)** bo'lgan ilovalarga ruxsat
beradi. Umumiy maqsadli yordamchi ilova sifatida bu ruxsatni olish yuqori
ehtimol bilan rad etilardi.

**Hal qilingan yechim:** `Action.SendSms` endi `SEND_SMS` ruxsatini
umuman so'ramaydi. Buning o'rniga `Intent(Intent.ACTION_SENDTO,
Uri.parse("smsto:..."))` orqali tizimning o'z SMS ilovasini raqam va
matn oldindan to'ldirilgan holda ochadi — yuborish tugmasini
foydalanuvchining o'zi bosadi, xuddi "SMS link" kabi. Bu holatda hech
qanday maxsus ruxsat kerak emas va Play Console bunga e'tiroz
bildirmaydi. `SEND_SMS` manifestdan va runtime so'rov ro'yxatidan olib
tashlandi (`AndroidManifest.xml`, `MainActivity.kt`).

## READ_CONTACTS

**Nega kerak:** Foydalanuvchi "nechta kontaktim bor" kabi savol bersa
javob berish uchun (`JarvisAccessibilityService.readContactsSummary()`).
**Muhim:** ism, familiya yoki telefon raqamlarining o'zi hech qachon
o'qilmaydi/chiqarilmaydi — faqat son (`ContactsContract.Contacts._ID`
ustunining soni). Play Console'ga aynan shu cheklovni yozish kerak,
chunki "nega kontaktlarni o'qiysiz" degan savolga eng kuchli javob shu.

## WRITE_SETTINGS

Bu "maxsus ruxsat" (special permission) bo'lib, oddiy ro'yxatdagi
cheklangan ruxsatlar qatoriga kirmaydi, lekin baribir foydalanuvchi
qo'lda yoqishi kerak (`Settings.ACTION_MANAGE_WRITE_SETTINGS`). Play
Console odatda bu haqida alohida forma so'ramaydi, lekin ilova
tavsifida nima uchun kerakligini (masalan ekran yorqinligini
o'zgartirish) tushuntirish tavsiya etiladi.

## BIND_ACCESSIBILITY_SERVICE

Alohida fayl: `accessibility-service-declaration.md`.

## READ_CALENDAR

**Nega so'ralgan:** "Rejalar" funksiyasi — foydalanuvchi ovoz orqali
eslatma/reja qo'yganda, Oraql shu rejani qurilma taqvimidagi voqealar
bilan birlashtirib ("bugun/bu hafta/bu oy nima bor" kabi) tahlil qiladi.

**Qanday ishlatiladi:** `plans/CalendarReader.kt` — FAQAT o'qiydi
(`CalendarContract.Instances` so'rovi), hech qachon yozmaydi,
o'zgartirmaydi yoki o'chirmaydi. Hech qayerga yuborilmaydi — faqat
ekranda/ovozda foydalanuvchining o'ziga aytiladi.

**Ixtiyoriyligi:** bu ruxsat berilmasa ham ilova ishlayveradi — faqat
taqvim voqealarisiz, Oraqlning o'z rejalari bilan. Shuning uchun
`PlansActivity`da alohida, asosiy oqimdan tashqarida so'raladi (onboarding
yoki "kerakli ruxsatlar" ro'yxatida emas).

READ_CALENDAR Google Play'ning "cheklangan ruxsatlar" ro'yxatida emas
(SEND_SMS kabi emas) — oddiy "dangerous permission", alohida deklaratsiya
formasi talab qilinmaydi, lekin Data Safety bo'limida ko'rsatilishi kerak
(`data-safety-form.md`ni yangilash kerak).

## Umumiy tavsiya

Birinchi Play Store relizini **minimal ruxsatlar to'plami** bilan
chiqarish — RECORD_AUDIO, INTERNET, POST_NOTIFICATIONS,
FOREGROUND_SERVICE(_MICROPHONE) va AccessibilityService (faqat OpenApp/
OpenUrl/TapOnScreen uchun). SEND_SMS, READ_CONTACTS va
WRITE_SETTINGS'ni keyingi versiyada, haqiqiy foydalanuvchi talabi va
Google'ning tasdig'idan so'ng qo'shish — bu birinchi marta rad
etilish ehtimolini sezilarli kamaytiradi.
