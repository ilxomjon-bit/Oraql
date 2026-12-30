import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("com.google.devtools.ksp")
}

// Signing parollari koddan ALOHIDA, `keystore.properties` faylida saqlanadi
// (bu fayl .gitignore'da — hech qachon versiya nazoratiga tushmaydi).
// Fayl topilmasa (masalan CI'da yoki boshqa dasturchida), release build
// signsiz davom etadi va buni aniq ogohlantiradi — jim qolib, debug kalit
// bilan "soxta" imzolanib ketmaydi.
val keystorePropertiesFile = rootProject.file("keystore.properties")
val keystoreProperties = Properties().apply {
    if (keystorePropertiesFile.exists()) {
        keystorePropertiesFile.inputStream().use { load(it) }
    }
}
val hasReleaseSigning = keystorePropertiesFile.exists()

android {
    namespace = "com.jarvis.assistant"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.jarvis.assistant"
        minSdk = 26
        targetSdk = 34
        versionCode = 1
        versionName = "0.1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = file(keystoreProperties.getProperty("storeFile"))
                storePassword = keystoreProperties.getProperty("storePassword")
                keyAlias = keystoreProperties.getProperty("keyAlias")
                keyPassword = keystoreProperties.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            } else {
                logger.warn(
                    "OGOHLANTIRISH: keystore.properties topilmadi — release build " +
                        "IMZOLANMAYDI. Play Store'ga yuklash uchun avval release " +
                        "keystore yarating (docs/play-store/CHECKLIST.md'ga qarang)."
                )
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    lint {
        // Sandbox muhitida Maven Central'ga ba'zan rate-limit (429) bo'lgani
        // uchun lint'ning o'z bog'liqliklarini yuklab bo'lmay qoladi — bu
        // signing yoki kod sifatiga aloqasi yo'q muhit muammosi, shuning
        // uchun checkReleaseBuilds o'chirilgan.
        checkReleaseBuilds = false
        abortOnError = false
    }
    testOptions {
        unitTests {
            // org.json Android'ning android.jar'idagi stub (har bir metodi
            // "not mocked" deb exception tashlaydi) — aslida ishlaydigan
            // org.json:json kutubxonasi test classpath'ida shu stub'ni
            // qoplaydi, shunda ActionParser testlari haqiqiy JSON bilan ishlaydi.
            isIncludeAndroidResources = false
        }
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
    // Runtime ruxsat so'rash (registerForActivityResult) uchun
    implementation("androidx.activity:activity-ktx:1.9.2")
    implementation("com.google.android.material:material:1.12.0")
    implementation("androidx.lifecycle:lifecycle-service:2.8.4")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.4")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")
    implementation("androidx.browser:browser:1.8.0")
    // API kalitni shifrlangan holda saqlash uchun (ApiKeyStore.kt)
    implementation("androidx.security:security-crypto:1.1.0-alpha06")
    // Ixtiyoriy biometrik qulf (barmoq izi/yuz) — ilovani ochishdan oldin
    implementation("androidx.biometric:biometric:1.1.0")
    // Claude API'ga HTTP so'rovlar uchun (ClaudeProvider.kt)
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    // AuditLog'ni doimiy (persistent) saqlash uchun (privacy/*.kt)
    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    ksp("androidx.room:room-compiler:2.6.1")
    // Offline (internetsiz) nutq tanish uchun — SpeechToText internet talab
    // qiladigan Google xizmatiga bog'liq, Vosk esa qurilmada, offline ishlaydi
    // (voice/VoskOfflineRecognizer.kt). Model fayli ilovaga QO'SHILMAGAN —
    // birinchi ishga tushganda foydalanuvchi o'zi yuklab oladi (MainActivity).
    implementation("com.alphacephei:vosk-android:0.3.47")
    implementation("net.java.dev.jna:jna:5.13.0@aar")
    // Haqiqiy neyron speaker-embedding modeli uchun (voice/TFLiteSpeakerEmbeddingExtractor.kt).
    // Model fayli ilova bilan birga kelmaydi — foydalanuvchi o'zi import qiladi.
    implementation("org.tensorflow:tensorflow-lite:2.14.0")

    // --- Testlar ---
    // ActionParser org.json'dan foydalanadi; Android stub'i (android.jar)
    // unit-testda "not mocked" deb xato beradi — shuning uchun haqiqiy
    // org.json:json kutubxonasini faqat test classpath'ga qo'shamiz.
    testImplementation("org.json:json:20231013")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.8.1")

    // Instrumentatsiya (androidTest) testlari — haqiqiy Android muhiti
    // (Room, SharedPreferences, Context) kerak bo'lgan narsalarni sinaydi,
    // emulyator/qurilmada ishga tushadi (./gradlew connectedAndroidTest).
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation("androidx.test:core:1.6.1")
    androidTestImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.8.1")
}
