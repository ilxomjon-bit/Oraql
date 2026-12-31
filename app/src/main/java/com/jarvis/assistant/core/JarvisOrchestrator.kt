package com.jarvis.assistant.core

import android.content.Context
import com.jarvis.assistant.accessibility.JarvisAccessibilityService
import com.jarvis.assistant.locale.LocaleManager
import com.jarvis.assistant.permission.Action
import com.jarvis.assistant.permission.ConsentManager
import com.jarvis.assistant.permission.RiskLevel
import com.jarvis.assistant.voice.ContinuousWakeWordListener
import com.jarvis.assistant.voice.PushToTalk
import com.jarvis.assistant.voice.SpeakerVerifier
import com.jarvis.assistant.voice.SpeechBackend
import com.jarvis.assistant.voice.SpeechBackendPreferences
import com.jarvis.assistant.voice.SpeechToText
import com.jarvis.assistant.voice.TextToSpeech
import com.jarvis.assistant.voice.VoskOfflineRecognizer
import com.jarvis.assistant.voice.WakeWordDetector
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.launch

/**
 * Markaziy oqim:
 *   ovoz (STT) -> AiBridge (fikrlash, Persona bilan) -> Action -> ConsentManager -> bajarish -> TTS
 *
 * Shu klass tufayli Jarvis "shunchaki AI API'ga o'tkazuvchi" emas — u o'z
 * Persona'si bilan qaror qabul qiladi, har bir amalni o'zi nazorat qiladi,
 * va faqat kerak bo'lganda tashqi AI'dan maslahat so'raydi.
 */
class JarvisOrchestrator(
    private val context: Context,
    // Claude — asosiy provayder, GPT — zaxira (fallback). Agar Claude
    // kaliti yo'q yoki Claude server xato bersa (AiBridge.think() ichida
    // avtomatik), keyingi ro'yxatdagi provayder (GPT) sinab ko'riladi —
    // Jarvisning o'zi (Persona, qaror qabul qilish) o'zgarmaydi. Har
    // ikkala kalit ham yo'q bo'lsa, oddiygina "hech bir AI javob
    // bermadi" xatosi qaytadi (ai_unreachable string'i orqali
    // foydalanuvchiga aytiladi).
    private val aiBridge: AiBridge = AiBridge(
        listOf(
            ClaudeProvider(context),
            GptProvider(context),
            GeminiProvider(context),
            GrokProvider(context),
            DeepSeekProvider(context),
            MistralProvider(context),
            QwenProvider(context),
            GroqProvider(context),
            PerplexityProvider(context),
            CohereProvider(context),
            YandexGptProvider(context)
        )
    ),
    private val persona: Persona = DefaultPersona.jarvis
) {
    private val stt = SpeechToText(context)
    private val offlineStt = VoskOfflineRecognizer(context)
    private val tts = TextToSpeech(context)
    // Qurilmada doimiy saqlanadi va faqat so'nggi N xabarni ushlab turadi
    // (ConversationMemory.kt) — xizmat qayta ishga tushsa ham Oraql hamma
    // narsani unutmaydi, lekin AI'ga yuboriladigan tarix ham cheksiz o'smaydi.
    private val conversationHistory: MutableList<String> = ConversationMemory.load(context)

    // Standart holatda wake-word o'chirilgan (PushToTalk — hech narsa qilmaydi,
    // faqat tugma orqali ishlaydi). Foydalanuvchi ANIQ yoqqandagina
    // ContinuousWakeWordListener ishga tushadi (enableWakeWord()).
    private var wakeWordDetector: WakeWordDetector = PushToTalk()
    private var wakeWordEnabled = false

    /**
     * "Oraql" so'zini doimiy tinglashni yoqadi. MUHIM: bu doimiy ravishda
     * mikrofonni ishlatadi va Google'ning onlayn nutq-tanish xizmatiga
     * yuboradi (ContinuousWakeWordListener'dagi izohga qarang) — shuning
     * uchun faqat foydalanuvchi MainActivity'da ANIQ ogohlantirishni
     * ko'rib, o'zi yoqqanda chaqirilishi kerak.
     */
    fun enableWakeWord() {
        if (wakeWordEnabled) return
        wakeWordEnabled = true
        wakeWordDetector = ContinuousWakeWordListener(context)
        wakeWordDetector.start {
            // "Oraql" eshitilgach, darhol buyruqni tinglashga o'tamiz —
            // xuddi foydalanuvchi tugmani bosgandek.
            onPushToTalk()
        }
    }

    fun disableWakeWord() {
        wakeWordEnabled = false
        wakeWordDetector.stop()
        wakeWordDetector = PushToTalk()
    }

    fun isWakeWordEnabled(): Boolean = wakeWordEnabled

    /**
     * Foydalanuvchi mikrofon tugmasini bosganda chaqiriladi (push-to-talk).
     * Qaysi tanish usuli (online/offline) ishlatilishi SpeechBackendPreferences
     * orqali tanlanadi — standart ONLINE (Android/Google xizmati).
     */
    fun onPushToTalk() {
        // Qisqa signal — foydalanuvchi mikrofon yoqilganini, Oraql endi
        // tinglayotganini bilib olishi uchun (ko'rinmas holatda, masalan
        // fon rejimida yoki ekran o'chiq paytda ayniqsa foydali).
        playListeningCue()
        when (SpeechBackendPreferences.get(context)) {
            SpeechBackend.ONLINE -> stt.startListening(
                onResult = { userText -> handleUserMessage(userText) },
                onError = { code ->
                    val messageRes = if (code == com.jarvis.assistant.voice.SpeechToText.ERROR_NO_PERMISSION) {
                        com.jarvis.assistant.R.string.stt_permission_required
                    } else {
                        com.jarvis.assistant.R.string.stt_listen_error
                    }
                    tts.speak(context.getString(messageRes))
                }
            )

            SpeechBackend.OFFLINE -> {
                val langCode = LocaleManager.getSelectedLanguage(context)
                @OptIn(kotlinx.coroutines.DelicateCoroutinesApi::class)
                GlobalScope.launch(Dispatchers.Main) {
                    offlineStt.startListening(
                        languageCode = langCode,
                        onResult = { userText -> handleUserMessage(userText) },
                        onError = { message -> tts.speak(message) }
                    )
                }
            }
        }
    }

    private fun handleUserMessage(userText: String) {
        // Panika so'zi — AI'ga YUBORISHDAN OLDIN, hech qanday tasdiqsiz
        // tekshiriladi (tasdiq dialogi o'zi vaqt oladi va bu holatda darhol
        // amalga oshirilishi kerak). Mos kelsa — barcha sezgir ma'lumot
        // o'chiriladi va bu yerda to'xtaydi, AI'ga hech narsa yubormaydi.
        if (com.jarvis.assistant.core.PanicWordPreferences.matches(context, userText)) {
            @OptIn(kotlinx.coroutines.DelicateCoroutinesApi::class)
            GlobalScope.launch(Dispatchers.Main) {
                performPanicWipe()
            }
            return
        }

        conversationHistory.add("Foydalanuvchi: $userText")

        // AiBridge orqali tashqi AI'dan maslahat olinadi — bu o'zi ham
        // "leavesDevice" amal hisoblanadi, shuning uchun alohida tasdiq so'raladi.
        @OptIn(kotlinx.coroutines.DelicateCoroutinesApi::class)
        GlobalScope.launch(Dispatchers.Main) {
            val consentForAi = ConsentManager.requestConsent(
                context,
                Action.SendTextToAi(userText.take(60))
            )
            if (!consentForAi) {
                tts.speak(context.getString(com.jarvis.assistant.R.string.ai_declined_by_user))
                return@launch
            }

            // Tanlangan tilni Persona'ning system promptiga qo'shib yuboramiz,
            // shunda tashqi AI ham javobni shu tilda qaytaradi.
            val langName = when (LocaleManager.getSelectedLanguage(context)) {
                "en" -> "English"
                "ru" -> "русский"
                "zh" -> "中文"
                "ko" -> "한국어"
                "ja" -> "日本語"
                "es" -> "español"
                "pt" -> "português"
                "fr" -> "français"
                "de" -> "Deutsch"
                "ar" -> "العربية"
                "tr" -> "Türkçe"
                "fa" -> "فارسی"
                "hi" -> "हिन्दी"
                "ur" -> "اردو"
                "bn" -> "বাংলা"
                "id" -> "Bahasa Indonesia"
                "it" -> "italiano"
                else -> "o'zbek"
            }
            // create_plan uchun AI nisbiy sanalarni ("ertaga", "3 kundan keyin")
            // to'g'ri hisoblashi uchun joriy sana/vaqtni aniq aytib qo'yamiz —
            // aks holda AI buni taxmin qilishga majbur bo'lardi.
            val nowFormatted = java.text.SimpleDateFormat(
                "yyyy-MM-dd'T'HH:mm:ss (EEEE)", java.util.Locale.getDefault()
            ).format(java.util.Date())
            val localizedPersona = persona.copy(
                systemIdentity = persona.systemIdentity +
                    "\nJavobni ${langName} tilida ber." +
                    "\nHozirgi sana va vaqt: $nowFormatted."
            )

            val reply = try {
                aiBridge.think(localizedPersona, userText, conversationHistory)
            } catch (e: Exception) {
                buildAiFailureMessage(e)
            }

            // AI javobidan odam o'qiydigan matn va (agar bo'lsa) bajariladigan
            // Action'ni ajratib olamiz. "JSON blok" foydalanuvchiga aytilmaydi.
            val parsed = ActionParser.parse(reply)
            conversationHistory.add("Jarvis: ${parsed.spokenText}")
            // Chegaradan oshgan eski qatorlarni tashlab, darhol diskka yozamiz —
            // shunda xizmat kutilmaganda to'xtab qolsa ham suhbat yo'qolmaydi.
            while (conversationHistory.size > ConversationMemory.MAX_MESSAGES) {
                conversationHistory.removeAt(0)
            }
            ConversationMemory.save(context, conversationHistory)
            tts.speak(parsed.spokenText)

            val action = parsed.action ?: return@launch

            // Reja yaratish/ko'rsatish — AccessibilityService shart emas,
            // chunki faqat mahalliy ma'lumot (Room) bilan ishlaydi. Shunga
            // qaramay, ConsentManager orqali o'tadi — foydalanuvchi nima
            // saqlanayotganini/so'ralayotganini ko'rib tasdiqlaydi.
            if (action is Action.CreatePlan) {
                val approved = ConsentManager.requestConsent(context, action)
                if (approved) {
                    val datetime = parsed.extra["datetime"].orEmpty()
                    val millis = try {
                        java.text.SimpleDateFormat(
                            "yyyy-MM-dd'T'HH:mm:ss", java.util.Locale.getDefault()
                        ).parse(datetime)?.time
                    } catch (e: java.text.ParseException) {
                        null
                    }
                    if (millis == null) {
                        tts.speak(context.getString(com.jarvis.assistant.R.string.plan_invalid_datetime))
                    } else {
                        val recurrence = try {
                            com.jarvis.assistant.plans.PlanRecurrence.valueOf(
                                parsed.extra["recurrence"].orEmpty().uppercase()
                            )
                        } catch (e: IllegalArgumentException) {
                            com.jarvis.assistant.plans.PlanRecurrence.NONE
                        }
                        val reminderMinutes = parsed.extra["reminder_minutes_before"]?.toIntOrNull() ?: 10
                        com.jarvis.assistant.plans.PlanManager.create(
                            context, parsed.extra["title"].orEmpty(), millis, recurrence, reminderMinutes
                        )
                        tts.speak(context.getString(com.jarvis.assistant.R.string.plan_created))
                    }
                }
                return@launch
            }

            if (action is Action.WebSearch) {
                val approved = ConsentManager.requestConsent(context, action)
                if (approved) {
                    val query = parsed.extra["query"].orEmpty()
                    val url = "https://www.google.com/search?q=" +
                        java.net.URLEncoder.encode(query, "UTF-8")
                    com.jarvis.assistant.web.WebGateway.openUrlDirect(context, url)
                }
                return@launch
            }

            if (action is Action.ShowPlans) {
                val approved = ConsentManager.requestConsent(context, action)
                if (approved) {
                    val period = try {
                        com.jarvis.assistant.plans.PlanPeriod.valueOf(
                            parsed.extra["period"].orEmpty().uppercase()
                        )
                    } catch (e: IllegalArgumentException) {
                        com.jarvis.assistant.plans.PlanPeriod.DAY
                    }
                    val summary = com.jarvis.assistant.plans.PlanManager.summarize(
                        context, period, LocaleManager.getSelectedLanguage(context)
                    )
                    tts.speak(summary)
                }
                return@launch
            }

            // XAVFSIZLIK QATLAMI: yuqori xavfli amallar uchun, ConsentManager
            // dialogini ko'rsatishdan OLDIN, so'rovni haqiqatan ham qurilma
            // egasi berganini ovoz orqali tekshiramiz (speaker verification).
            // Bu — boshqa birov (masalan fon tovushi, boshqa odam, yozib
            // qo'yilgan audio) Jarvisni yuqori xavfli amalga undab qo'ymasligi
            // uchun qo'shimcha himoya qatlami; ConsentManager'ning o'zidagi
            // "Ha/Yo'q" dialogi bundan mustasno saqlanib qoladi.
            if (action.riskLevel == RiskLevel.HIGH && SpeakerVerifier.isEnrolled(context)) {
                val verified = SpeakerVerifier.verify(context)
                if (!verified) {
                    tts.speak(context.getString(com.jarvis.assistant.R.string.speaker_mismatch))
                    return@launch
                }
            }

            val service = JarvisAccessibilityService.currentInstance()
            if (service == null) {
                tts.speak(context.getString(com.jarvis.assistant.R.string.accessibility_not_enabled))
                return@launch
            }

            service.requestExecute(action, parsed.extra) { executed, resultMessage ->
                // Natija AuditLog'da (ConsentManager orqali) allaqachon qayd etilgan.
                // resultMessage faqat bajarishda muammo bo'lsa (masalan ruxsat
                // yo'qligi) to'ldiriladi — shuni foydalanuvchiga aytamiz.
                if (executed && resultMessage != null) {
                    tts.speak(resultMessage)
                }
            }
        }
    }

    /**
     * AiBridge.think() dan kelgan xatoni foydalanuvchiga TUSHUNARLI qilib
     * aytib beradi — oldin hamma holatda bitta umumiy "ai_unreachable"
     * xabari ishlatilardi, bu esa foydalanuvchiga nima qilish kerakligini
     * (kalit kiritish, internetni tekshirish va h.k.) aytmasdi.
     */
    private fun buildAiFailureMessage(e: Exception): String {
        val hasClaudeKey = ApiKeyStore.hasClaudeApiKey(context)
        val hasOpenAiKey = ApiKeyStore.hasOpenAiApiKey(context)
        val hasGeminiKey = ApiKeyStore.hasGeminiApiKey(context)
        val hasGrokKey = ApiKeyStore.hasGrokApiKey(context)
        val hasDeepSeekKey = ApiKeyStore.hasDeepSeekApiKey(context)
        val hasAnyOtherKey = ApiKeyStore.hasMistralApiKey(context) ||
            ApiKeyStore.hasQwenApiKey(context) ||
            ApiKeyStore.hasGroqApiKey(context) ||
            ApiKeyStore.hasPerplexityApiKey(context) ||
            ApiKeyStore.hasCohereApiKey(context) ||
            ApiKeyStore.hasYandexGptApiKey(context)

        // Eng keng tarqalgan va eng foydali holat: hech qanday kalit umuman
        // kiritilmagan — bu holda sabab aniq, boshqa tekshiruv kerak emas.
        if (!hasClaudeKey && !hasOpenAiKey && !hasGeminiKey && !hasGrokKey && !hasDeepSeekKey && !hasAnyOtherKey) {
            return context.getString(com.jarvis.assistant.R.string.ai_no_keys_configured)
        }

        // AiBridge har bir provayderning oxirgi xatosini `cause` sifatida
        // ilova qiladi (ClaudeProvider/GptProvider — IOException, masalan
        // "Claude API xatosi (401): ..."). Shu matndan taxminiy sabab topamiz.
        val cause = e.cause ?: e
        val message = cause.message.orEmpty()

        return when {
            cause is java.net.UnknownHostException || message.contains("UnknownHost", ignoreCase = true) ->
                context.getString(com.jarvis.assistant.R.string.ai_no_internet)

            message.contains("(401)") || message.contains("(403)") ->
                context.getString(com.jarvis.assistant.R.string.ai_invalid_key)

            message.contains("(429)") ->
                context.getString(com.jarvis.assistant.R.string.ai_rate_limited)

            else -> context.getString(com.jarvis.assistant.R.string.ai_unreachable)
        }
    }

    fun shutdown() {
        wakeWordDetector.stop()
        stt.stop()
        offlineStt.stop()
        tts.shutdown()
        toneGenerator?.release()
    }

    /**
     * Panika so'zi aytilganda ishga tushadi: barcha sezgir ma'lumotni
     * mahalliy ravishda o'chiradi (hech qayerga yubormaydi, shunchaki
     * o'chiradi). Panika iborasining o'zi ham o'chiriladi — qayta
     * ishlatish uchun foydalanuvchi uni Sozlamalardan yangidan kiritishi
     * kerak (bitta marta ishlaydigan himoya).
     */
    private suspend fun performPanicWipe() {
        com.jarvis.assistant.core.ApiKeyStore.clearClaudeApiKey(context)
        com.jarvis.assistant.core.ApiKeyStore.clearOpenAiApiKey(context)
        com.jarvis.assistant.core.ApiKeyStore.clearGeminiApiKey(context)
        com.jarvis.assistant.core.ApiKeyStore.clearGrokApiKey(context)
        com.jarvis.assistant.core.ApiKeyStore.clearDeepSeekApiKey(context)
        com.jarvis.assistant.core.ApiKeyStore.clearMistralApiKey(context)
        com.jarvis.assistant.core.ApiKeyStore.clearQwenApiKey(context)
        com.jarvis.assistant.core.ApiKeyStore.clearGroqApiKey(context)
        com.jarvis.assistant.core.ApiKeyStore.clearPerplexityApiKey(context)
        com.jarvis.assistant.core.ApiKeyStore.clearCohereApiKey(context)
        com.jarvis.assistant.core.ApiKeyStore.clearYandexGptApiKey(context)
        com.jarvis.assistant.privacy.AuditLog.clear(context)
        com.jarvis.assistant.core.ConversationMemory.clear(context)
        com.jarvis.assistant.plans.PlanManager.clearAll(context)
        com.jarvis.assistant.voice.SpeakerVerifier.reset(context)
        com.jarvis.assistant.core.PanicWordPreferences.disable(context)
        conversationHistory.clear()
        // Muvaffaqiyat haqida ovozda HECH NARSA aytmaymiz — agar bu
        // birov majburlagan holat bo'lsa, ovozli tasdiq xavfni oshirishi
        // mumkin. Jim, tez va to'liq bajariladi.
    }

    private var toneGenerator: android.media.ToneGenerator? = null

    private fun playListeningCue() {
        try {
            val tg = toneGenerator ?: android.media.ToneGenerator(
                android.media.AudioManager.STREAM_NOTIFICATION, 70
            ).also { toneGenerator = it }
            tg.startTone(android.media.ToneGenerator.TONE_PROP_BEEP, 120)
        } catch (e: RuntimeException) {
            // Ba'zi qurilmalarda tovush kanali band bo'lishi mumkin —
            // signal shunchaki chalinmaydi, lekin tinglash baribir davom etadi.
        }
    }
}
