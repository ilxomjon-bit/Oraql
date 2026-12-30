# AccessibilityService deklaratsiyasi — Play Console formasi uchun

Google Play, `BIND_ACCESSIBILITY_SERVICE`dan foydalanadigan har bir ilovadan
Play Console'da alohida **"Accessibility API Declaration Form"**ni
to'ldirishni va ko'pincha **demo video** yuklashni talab qiladi. Bu hujjat
o'sha formaga javob yozishda foydalanish uchun tayyorlangan.

## Nega AccessibilityService kerak?

Oraql — ovozli buyruq orqali qurilmani boshqaradigan yordamchi (masalan:
"WhatsApp'ni och", "Yubor tugmasini bos"). Bunday amallarni bajarish uchun
Android'da **faqat bitta** rasmiy, hujjatlashtirilgan yo'l bor —
`AccessibilityService` (`performAction(ACTION_CLICK)` va shunga o'xshash
API'lar orqali). Boshqa (masalan root, maxsus tizim ruxsatlari) yo'llar
oddiy ilova uchun mavjud emas yoki tizim tomonidan taqiqlangan.

**Formadagi "Core use case" maydoniga yoziladigan matn (namuna):**

> Oraql is a voice-controlled personal assistant. Its core functionality is
> to let the user control their device and apps using spoken commands
> (e.g. "open WhatsApp", "tap Send"). This requires programmatic access to
> perform clicks and read on-screen element labels (button text /
> content-description) so the assistant can locate the element the user
> asked for. Every single accessibility action is preceded by an explicit
> in-app confirmation dialog naming the exact action before it is
> performed — the service never acts autonomously.

## Ilova bu ruxsatdan FOYDALANMAYDIGAN ishlar (formada aniq yozish kerak)

- Ekran matnini tashqariga yubormaydi (reklama, analitika, boshqa
  server) — faqat lokal qidiruv uchun o'qiydi (`tapOnScreen`).
- Parol maydonlarini maxsus o'qimaydi yoki saqlamaydi.
- Fon rejimida foydalanuvchi bilmagan holda amal bajarmaydi — har bir amal
  oldidan `ConsentManager` dialogi ko'rsatiladi (kodga qarang:
  `permission/ConsentManager.kt`).

## Demo video uchun stsenariy (taxminan 30-60 soniya)

1. Ilovani ochish, "Accessibility sozlamalarini ochish" tugmasini bosish,
   tizim sozlamalarida xizmatni yoqish (bu — foydalanuvchining o'zi
   qiladigan, majburlanmagan qadam ekanini ko'rsatish).
2. Mikrofon tugmasini bosib, masalan "Xronometrni och" deb aytish.
3. Ekranda "Ha/Yo'q" tasdiq dialogi chiqishini ko'rsatish.
4. "Ha" bosilgach, ilova haqiqatan ochilishini ko'rsatish.
5. Qisqa izoh (ekran yozuvi yoki ovoz orqali): "Har bir amal foydalanuvchi
   tasdig'isiz bajarilmaydi."

## Qo'shimcha eslatma (halol xavf baholash)

Google Play'ning Accessibility siyosati juda qattiq va ko'pincha
"umumiy maqsadli assistant" ilovalarini rad etadi, agar ular
Accessibility'ni **asosiy, almashtirib bo'lmaydigan** funksiya sifatida
aniq ko'rsata olmasa. Agar ilova rad etilsa, muqobil yo'l — faqat
`OpenApp`/`OpenUrl` kabi Accessibility talab qilmaydigan amallarni
qoldirib, `TapOnScreen`ni ixtiyoriy/kengaytirilgan funksiya sifatida
alohida, kichikroq modulga chiqarish (bu hal qiluvchi funksiya emasligini
ko'rsatish uchun).
