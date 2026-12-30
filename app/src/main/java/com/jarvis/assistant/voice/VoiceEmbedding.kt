package com.jarvis.assistant.voice

import kotlin.math.ln
import kotlin.math.cos
import kotlin.math.PI
import kotlin.math.sqrt
import kotlin.math.max

/**
 * Ovoz namunalaridan (PCM) qisqa, sobit uzunlikdagi "ovoz izi" (embedding)
 * hisoblaydi — og'ir ML modelsiz, faqat chastota spektri asosida.
 *
 * MUHIM (xavfsizlik va aniqlik haqida halol eslatma): bu — soddalashtirilgan,
 * spektral energiya asosidagi usul (to'liq o'qitilgan speaker-embedding
 * neyron modeli emas). U fon shovqinidan farqli, "boshqa ovoz balki ekan"
 * darajasida GROSS tekshiruv beradi. `SpeakerVerifier` endi standart
 * holatda shuni ishlatadi, lekin foydalanuvchi haqiqiy .tflite modelni
 * import qilsa, avtomatik `TFLiteSpeakerEmbeddingExtractor`ga o'tadi
 * (qarang: `SpeakerModelManager`, `SpeakerVerifier`).
 */
object VoiceEmbedding : SpeakerEmbeddingExtractor {

    private const val FRAME_SIZE = 512 // 2^9, 16kHz'da ~32ms
    private const val HOP_SIZE = 256
    private const val BAND_COUNT = 24  // chastota spektrini shuncha bo'lakka ajratamiz

    override val embeddingSize: Int = BAND_COUNT

    override fun extract(samples: ShortArray): FloatArray {
        if (samples.size < FRAME_SIZE) return FloatArray(BAND_COUNT)

        val bandSums = DoubleArray(BAND_COUNT)
        var frameCount = 0

        // Pre-emphasis: yuqori chastotalarni biroz kuchaytirish — nutqda
        // tovush farqlarini aniqroq ko'rsatadi.
        val emphasized = FloatArray(samples.size)
        emphasized[0] = samples[0].toFloat()
        for (i in 1 until samples.size) {
            emphasized[i] = samples[i] - 0.97f * samples[i - 1]
        }

        var offset = 0
        while (offset + FRAME_SIZE <= emphasized.size) {
            val real = FloatArray(FRAME_SIZE)
            val imag = FloatArray(FRAME_SIZE)
            for (i in 0 until FRAME_SIZE) {
                // Hamming oynasi — chekka effektlarini kamaytiradi.
                val window = 0.54f - 0.46f * cos((2 * PI * i / (FRAME_SIZE - 1)).toFloat())
                real[i] = emphasized[offset + i] * window
            }

            fft(real, imag)

            // Faqat spektrning pastki yarmi (simmetrik qism) kerak.
            val half = FRAME_SIZE / 2
            val binsPerBand = max(1, half / BAND_COUNT)
            for (band in 0 until BAND_COUNT) {
                var energy = 0.0
                val start = band * binsPerBand
                val end = minOf(start + binsPerBand, half)
                for (k in start until end) {
                    val mag = sqrt((real[k] * real[k] + imag[k] * imag[k]).toDouble())
                    energy += mag
                }
                bandSums[band] += ln(1.0 + energy)
            }
            frameCount++
            offset += HOP_SIZE
        }

        if (frameCount == 0) return FloatArray(BAND_COUNT)

        val embedding = FloatArray(BAND_COUNT) { (bandSums[it] / frameCount).toFloat() }
        return EmbeddingMath.normalize(embedding)
    }

    /**
     * Oddiy iterativ Cooley-Tukey radix-2 FFT, joyida (in-place) ishlaydi.
     * `real`/`imag` uzunligi 2'ning darajasi bo'lishi shart (FRAME_SIZE).
     */
    private fun fft(real: FloatArray, imag: FloatArray) {
        val n = real.size
        var j = 0
        for (i in 1 until n) {
            var bit = n shr 1
            while (j and bit != 0) {
                j = j xor bit
                bit = bit shr 1
            }
            j = j xor bit
            if (i < j) {
                val tr = real[i]; real[i] = real[j]; real[j] = tr
                val ti = imag[i]; imag[i] = imag[j]; imag[j] = ti
            }
        }

        var len = 2
        while (len <= n) {
            val angle = -2 * PI / len
            val wr = cos(angle).toFloat()
            val wi = kotlin.math.sin(angle).toFloat()
            var i = 0
            while (i < n) {
                var curWr = 1f
                var curWi = 0f
                for (k in 0 until len / 2) {
                    val uR = real[i + k]
                    val uI = imag[i + k]
                    val vR = real[i + k + len / 2] * curWr - imag[i + k + len / 2] * curWi
                    val vI = real[i + k + len / 2] * curWi + imag[i + k + len / 2] * curWr
                    real[i + k] = uR + vR
                    imag[i + k] = uI + vI
                    real[i + k + len / 2] = uR - vR
                    imag[i + k + len / 2] = uI - vI
                    val nextWr = curWr * wr - curWi * wi
                    val nextWi = curWr * wi + curWi * wr
                    curWr = nextWr
                    curWi = nextWi
                }
                i += len
            }
            len = len shl 1
        }
    }
}
