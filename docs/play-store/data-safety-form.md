# Data Safety forma javoblari (Play Console)

Play Console > App content > Data safety bo'limida so'raladigan savollarga
tayyor javoblar. Bu bo'lim ingliz tilida to'ldiriladi (Play Console
talabi), shuning uchun matnlar ingliz tilida berilgan.

**Oxirgi yangilanish:** Rejalar/Taqvim, GPT (OpenAI) zaxira AI, Internetda
qidirish, biometrik qulf va avariya jurnali (crash log) funksiyalari
qo'shilgandan keyin (2026-12-31).

## Does your app collect or share any of the required user data types?

**Yes** (quyidagi toifalar bo'yicha — faqat haqiqatan to'g'ri bo'lgan
qutilarni belgilang, boshqalarini belgilamang).

## Data types

### Audio — Voice or sound recordings
- **Collected:** Yes
- **Shared:** Yes — with the AI service provider the user has configured
  (Anthropic Claude API and/or OpenAI API as a fallback; Google speech
  recognition when online speech-to-text mode is used), only while
  actively listening for a command.
- **Processed ephemerally:** Yes — not stored after transcription.
- **Purpose:** App functionality (voice command recognition).
- **Required or optional:** Required for voice features; the app also
  works without voice via manual UI actions where applicable.

### Personal info — Name / Contacts (count only)
- **Collected:** Yes (count only, not names/numbers)
- **Shared:** No
- **Purpose:** App functionality (answering "how many contacts do I have").

### Messages — SMS or MMS
- **Collected:** No (the app opens the device's own SMS app pre-filled on
  explicit user request; it does not collect/read existing SMS messages
  and does not send SMS itself — SEND_SMS permission was removed)
- **Shared:** No.

### Calendar
- **Collected:** Yes (optional — only if the user grants READ_CALENDAR)
  — event titles and times, read-only, used to merge with the user's own
  "Plans" (reminders) when summarizing "what's on today/this week".
- **Shared:** No — never transmitted anywhere, read and spoken/shown
  locally only.
- **Processed ephemerally:** Yes — read fresh on each summary request,
  not persisted in a separate store.
- **Purpose:** App functionality (schedule/plans summary).
- **Required or optional:** Optional — the app's own "Plans" feature
  works fully without this permission.

### App activity — App interactions / In-app actions
- **Collected:** Yes — local audit log of confirmed/denied actions, and
  user-created Plans (reminders) stored in a local database (Room).
- **Shared:** No — stored only on-device (Room/SQLite), never transmitted.
- **Purpose:** App functionality (user-visible action history and
  reminders/plans the user created).

### Text — user messages sent to the AI
- **Collected:** Yes — the text of a request, when it needs the AI
  (Claude, or OpenAI as a configured fallback) to interpret it or to
  answer a question.
- **Shared:** Yes — with that AI provider, for that one request only.
- **Purpose:** App functionality (assistant responses).
- **Required or optional:** Required for AI-assisted replies; local
  actions (opening a plan, reading contacts count, etc.) do not need this.

### Web search queries
- **Collected:** Yes — when the user asks Oraql to search the internet,
  the search phrase is sent to the search engine (opened in the device's
  own browser/Custom Tab) after the user confirms the action.
- **Shared:** Yes — with the search engine (e.g. Google Search), as with
  any normal web search.
- **Purpose:** App functionality (user-requested web search).

### Crash logs
- **Collected:** Yes — a local text file with the stack trace of the last
  app crash, kept only on-device.
- **Shared:** No automatically. The app offers, on next launch after a
  crash, to let the user send that single log file via their own email
  app (a normal "send email" intent) if they choose to report it — this
  is not sent automatically, and no third-party crash-reporting SDK is
  used.
- **Purpose:** App functionality / diagnostics (only at the user's own
  choice).

## Security practices

- **Is data encrypted in transit?** Yes, for data sent to the AI
  provider(s) and for web search (HTTPS/TLS).
- **Can users request data deletion?** Yes — in-app: voice profile reset,
  API key removal, clearing the action/conversation history, deleting
  individual Plans or all Plans, and the "panic phrase" feature which
  wipes all of the above (API keys, history, plans, voice profile) at
  once. No copy is kept on any server operated by the developer.
- **Is data encrypted at rest?** Partially — the voice embedding and API
  keys are stored using Android's EncryptedSharedPreferences; the action
  history, conversation memory and Plans (Room databases/SharedPreferences)
  are not separately encrypted beyond standard Android app-sandbox
  protection. Biometric unlock (if enabled) uses Android's own
  BiometricPrompt/Keystore and never stores biometric data in the app.

## Eslatma (ishlab chiquvchi uchun, forma qismi emas)

Play Console'ning Data Safety formasi doimiy yangilanib turadi — yuqoridagi
javoblar bu hujjat yozilgan paytdagi savol tarkibiga mos. Haqiqiy topshirish
oldidan Play Console'dagi so'nggi savol ro'yxatini tekshirib chiqish kerak.

Biometrik qulf (BiometricPrompt) va uyali ekran vidjeti (App Widget)
o'zlari hech qanday foydalanuvchi ma'lumotini yig'maydi yoki uzatmaydi —
shuning uchun yuqoridagi jadvalda alohida qator sifatida ko'rsatilmagan.
