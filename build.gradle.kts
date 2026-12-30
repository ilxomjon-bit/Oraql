// Loyihaning barcha modullari uchun umumiy plugin versiyalari shu yerda
// e'lon qilinadi (apply false — har bir modul kerak bo'lsa o'zi yoqadi).
plugins {
    id("com.android.application") version "8.5.2" apply false
    id("org.jetbrains.kotlin.android") version "1.9.24" apply false
    // kapt o'rniga KSP: bog'liqliklar daraxti ancha yengil (gRPC/protobuf/
    // Kotlin-compiler-runner tortmaydi) — shu muhitdagi tarmoq cheklovi
    // tufayli kapt qurilmasidan voz kechildi.
    id("com.google.devtools.ksp") version "1.9.24-1.0.20" apply false
}
