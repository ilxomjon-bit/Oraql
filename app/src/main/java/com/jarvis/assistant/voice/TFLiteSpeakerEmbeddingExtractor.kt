package com.jarvis.assistant.voice

import org.tensorflow.lite.Interpreter
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * HAQIQIY neyron model orqali ovoz embedding'i chiqaradi — TensorFlow Lite
 * `Interpreter` yordamida. `VoiceEmbedding`dagi spektral usuldan farqli,
 * bu klass haqiqatan o'qitilgan speaker-verification/embedding modelini
 * ishlatadi (foydalanuvchi import qilgan `.tflite` fayl orqali — qarang
 * `SpeakerModelManager`).
 *
 * MUHIM, HALOL CHEKLOV: Jarvis loyihasi hech qanday aniq, litsenziyasi
 * tekshirilgan speaker-embedding `.tflite` modelini o'zi bilan olib
 * yurmaydi va hech qanday yuklab olish manzilini taklif qilmaydi — bunday
 * modelni "topib" ko'rsatish (noaniq litsenziya/sifat bilan) halol emas.
 * Buning o'rniga bu klass **har qanday** mos keladigan, bitta kirish va
 * bitta chiqishga ega `.tflite` modelni qabul qiladi: model fayli
 * foydalanuvchi (yoki dasturchi) tomonidan o'zi tayyorlab/konvertatsiya
 * qilib import qilinadi. Kirish shakli modeldan DINAMIK o'qiladi (qattiq
 * yozilmagan), shuning uchun turli arxitekturadagi modellarga moslashadi —
 * lekin FAQAT xom to'lqin shakli (raw waveform) kirish qabul qiladigan
 * modellar bilan sinalgan; mel-spektrogramma kabi oldindan ishlov
 * berilgan kirish talab qiladigan modellar uchun qo'shimcha feature
 * extraction qatlami kerak bo'ladi (bu yerda yo'q — kengaytirish nuqtasi).
 */
class TFLiteSpeakerEmbeddingExtractor(modelFile: File) : SpeakerEmbeddingExtractor {

    private val interpreter = Interpreter(modelFile)

    // Modelning kirish/chiqish shaklini o'zidan o'qiymiz — qattiq yozilgan
    // o'lcham yo'q, shunda har xil arxitekturadagi (lekin bitta kirish/bitta
    // chiqish) modellar bilan ishlaydi.
    private val inputShape = interpreter.getInputTensor(0).shape() // masalan [1, 16000]
    private val outputShape = interpreter.getOutputTensor(0).shape() // masalan [1, 192]

    private val inputLength = inputShape.last()
    override val embeddingSize = outputShape.last()

    override fun extract(samples: ShortArray): FloatArray {
        // PCM 16-bit'ni [-1, 1] oralig'idagi floatga o'giramiz (standart
        // audio-model normallashtirish usuli).
        val floatSamples = FloatArray(inputLength)
        val copyLength = minOf(samples.size, inputLength)
        for (i in 0 until copyLength) {
            floatSamples[i] = samples[i] / 32768.0f
        }
        // Agar namuna modelning kutgan uzunligidan qisqa bo'lsa, qolgan
        // joy 0 bilan to'ldiriladi (sukut bo'yicha FloatArray'da shunday);
        // uzunroq bo'lsa, faqat boshidan `inputLength` olinadi.

        val inputBuffer = ByteBuffer.allocateDirect(inputLength * 4)
            .order(ByteOrder.nativeOrder())
        floatSamples.forEach { inputBuffer.putFloat(it) }
        inputBuffer.rewind()

        val outputBuffer = ByteBuffer.allocateDirect(embeddingSize * 4)
            .order(ByteOrder.nativeOrder())

        interpreter.run(inputBuffer, outputBuffer)

        outputBuffer.rewind()
        val embedding = FloatArray(embeddingSize) { outputBuffer.getFloat() }
        return EmbeddingMath.normalize(embedding)
    }

    fun close() {
        interpreter.close()
    }
}
