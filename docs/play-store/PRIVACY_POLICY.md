# Oraql (Jarvis Assistant) — Maxfiylik siyosati

*Oxirgi yangilanish: 2026-12-31*

Ushbu hujjat "Oraql" (kod nomi: Jarvis Assistant, `com.jarvis.assistant`)
ilovasining foydalanuvchi ma'lumotlari bilan qanday ishlashini tushuntiradi.

**Ommaviy manzil — tayyor va jonli (Play Console'ning "Privacy policy"
maydoniga shu URL qo'yiladi):**

`https://ilxomjon-bit.github.io/Oraql/`

(sahifa `ilxomjon-bit/Jarvis` repo'sining `docs/index.html` fayli sifatida
GitHub Pages orqali joylashtirilgan va tasdiqlangan).

## 1. Umumiy printsip

Oraql — **qurilmada ishlaydigan** (on-device) yordamchi. U hech qanday
ma'lumotni ishlab chiquvchining serveriga YUBORMAYDI. Faqat quyidagi aniq
holatlarda, har safar foydalanuvchining alohida tasdig'i (Ha/Yo'q
dialogi) bilan, uchinchi tomon xizmatlariga ma'lumot yuboriladi:
AI yordamchisidan maslahat so'ralganda (Anthropic Claude, yoki
foydalanuvchi sozlagan bo'lsa OpenAI zaxira sifatida), va foydalanuvchi
Internetdan biror narsa qidirishni so'raganda (qidiruv so'zi brauzerda
ochiladi).

## 2. Ilova to'playdigan/ishlatadigan ma'lumotlar

| Ma'lumot turi | Qayerda saqlanadi | Tashqariga yuboriladimi | Maqsad |
|---|---|---|---|
| Ovoz (mikrofon orqali) | Vaqtinchalik, xotirada | Ha — faqat matnga aylantirish uchun, Google yoki Vosk (offline) xizmatiga | Foydalanuvchi buyrug'ini tushunish |
| Ovoz "izi" (speaker embedding) | Qurilmada, shifrlangan (EncryptedSharedPreferences) | Yo'q, hech qachon | Yuqori xavfli amallarni faqat egasi so'raganini tekshirish |
| Claude API kaliti | Qurilmada, shifrlangan | Faqat Anthropic API'ga (so'rov headerida) | AI xizmatiga ulanish |
| Amallar tarixi (AuditLog) | Qurilmada, Room (mahalliy SQLite) | Yo'q, hech qachon | Foydalanuvchi o'z tarixini ko'rishi uchun |
| Foydalanuvchi AI'ga yuborgan matn | — | Ha, faqat tanlangan AI xizmatiga, har safar alohida tasdiq bilan | AI'dan javob olish |
| Kontaktlar soni (son, ism/raqam EMAS) | Faqat vaqtinchalik o'qiladi | Yo'q, hech qachon | Foydalanuvchi so'rasa, "nechta kontakt bor" deb aytish |
| SMS matni/raqami | Yuborish vaqtida tizim SMS xizmatiga uzatiladi | Operator orqali (oddiy SMS kabi) | Foydalanuvchi nomidan SMS yuborish — faqat aniq tasdiqdan keyin |
| Rejalar/eslatmalar (ovoz orqali yaratilgan) | Qurilmada, Room (mahalliy SQLite) | Yo'q, hech qachon | Foydalanuvchiga keyinroq eslatish, o'z rejalarini ko'rishi uchun |
| Taqvim voqealari (ixtiyoriy, faqat ruxsat berilsa) | Qurilmaning o'zidagi taqvim ilovasi | Yo'q, hech qachon — faqat O'QILADI, o'zgartirilmaydi | Rejalarni mavjud taqvim bilan birga tahlil qilish ("bugun/bu hafta nima bor") |
| OpenAI (GPT) API kaliti (ixtiyoriy, zaxira AI) | Qurilmada, shifrlangan | Faqat OpenAI API'ga (so'rov headerida), foydalanuvchi shu xizmatni tanlaganda | Zaxira AI xizmatiga ulanish |
| Internetda qidirish so'zi | — | Ha, qidiruv tizimiga (brauzerda ochiladi), faqat tasdiqdan keyin | Foydalanuvchi so'ragan qidiruvni bajarish |
| Suhbat xotirasi (oxirgi ~20 almashinuv) | Qurilmada, SharedPreferences | Yo'q, hech qachon | AI javoblarida oldingi kontekstni eslab qolish; "Tarixni tozalash" bilan o'chiriladi |
| Avariya (crash) jurnali | Qurilmada, oddiy matn fayl | Yo'q, avtomatik emas — faqat foydalanuvchi o'zi "Yuborish" tugmasini bosib, o'z elektron pochta ilovasi orqali yuborsa | Nosozlikni ishlab chiquvchiga bildirish, faqat foydalanuvchi xohlasa |
| "Panika so'zi" (foydalanuvchi o'zi kiritgan ibora) | Qurilmada | Yo'q, hech qachon | Aytilsa, barcha sezgir ma'lumotni (API kalitlar, tarix, rejalar, ovoz profili) darhol o'chirish |
| Biometrik qulf holati (yoqilgan/o'chirilgan) | Qurilmada, Android'ning o'z BiometricPrompt/Keystore tizimi orqali | Yo'q, hech qachon — ilova barmoq izi/yuz ma'lumotini o'zi KO'RMAYDI | Ilova ekranini qulflash |

## 3. Hech qachon yig'ilmaydigan/yuborilmaydigan narsalar

- Parollar, bank/to'lov ma'lumotlari
- Xom ovoz yozuvi doimiy saqlanmaydi (faqat matnga aylantirilgach o'chadi)
- Kontaktlar ro'yxatining o'zi (ism, raqam) hech qachon o'qilmaydi/chiqarilmaydi — faqat soni
- Joylashuv (GPS) — ilova umuman joylashuvni so'ramaydi

## 4. Foydalanuvchi nazorati

- Har bir tizim amali (ilova ochish, SMS, sozlama o'zgartirish va h.k.) oldidan
  aniq "Ha/Yo'q" dialogi ko'rsatiladi.
- Foydalanuvchi istalgan vaqtda:
  - Amallar tarixini o'chirishi (kelajakda: "Tarixni tozalash" tugmasi),
  - Ovoz profilini o'chirishi,
  - Claude/OpenAI API kalitlarini o'chirishi,
  - Wake-word va offline modelni o'chirib qo'yishi,
  - Alohida rejalarni yoki barchasini o'chirishi,
  - O'zi belgilagan "panika so'zi"ni aytib, barcha sezgir ma'lumotni
    (API kalitlar, tarix, suhbat xotirasi, rejalar, ovoz profili) bir
    zumda va ovozsiz o'chirishi mumkin.

## 5. Uchinchi tomon xizmatlari

- **Anthropic Claude API** — faqat foydalanuvchi tasdiqlagan xabarlar yuboriladi. [Anthropic maxfiylik siyosati](https://www.anthropic.com/privacy)
- **OpenAI API** (ixtiyoriy, zaxira AI, faqat foydalanuvchi o'zi sozlasa) — faqat tasdiqlangan xabarlar. [OpenAI maxfiylik siyosati](https://openai.com/policies/privacy-policy)
- **Google nutq-tanish xizmati** (standart, onlayn rejimda) — ovoz Google'ga yuboriladi, matnga aylantirish uchun. [Google maxfiylik siyosati](https://policies.google.com/privacy)
- **Vosk (offline rejim)** — hech narsa tashqariga yuborilmaydi, model qurilmada ishlaydi.
- **Qidiruv tizimi** (masalan Google Search) — faqat foydalanuvchi "internetdan qidir" deb so'rasa va tasdiqlasa, qidiruv so'zi brauzerda ochiladi.

## 6. Bolalar maxfiyligi

Ilova 13 yoshdan kichik bolalarga qaratilmagan va ularning ma'lumotlarini
ataylab yig'maydi.

## 7. Bog'lanish

Savollar uchun: ilxomjonusmanjonovichyusupov@gmail.com
