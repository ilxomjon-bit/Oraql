package com.jarvis.assistant.voice

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Xom audio namunalarini (PCM) yozib oladi — ovoz tanlovchi (SpeakerVerifier)
 * uchun. SpeechRecognizer'dan farqli, bu yerda matn emas, balki ovozning
 * o'zi (chastota xususiyatlari) kerak bo'ladi.
 */
object AudioRecorder {

    const val SAMPLE_RATE = 16_000

    /**
     * `durationMs` millisekund davomida yozib, 16-bit mono PCM namunalarini qaytaradi.
     * RECORD_AUDIO ruxsati yo'q bo'lsa, null qaytaradi (chaqiruvchi shu holatni
     * alohida ko'rsatishi kerak — bu yerda dialog ko'rsatilmaydi).
     */
    suspend fun record(context: Context, durationMs: Int): ShortArray? = withContext(Dispatchers.IO) {
        val hasPermission = ContextCompat.checkSelfPermission(
            context, Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasPermission) return@withContext null

        val minBufferSize = AudioRecord.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        if (minBufferSize <= 0) return@withContext null

        val bufferSize = minBufferSize * 2
        val recorder = AudioRecord(
            MediaRecorder.AudioSource.MIC,
            SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
            bufferSize
        )

        if (recorder.state != AudioRecord.STATE_INITIALIZED) {
            recorder.release()
            return@withContext null
        }

        val totalSamples = (SAMPLE_RATE.toLong() * durationMs / 1000L).toInt()
        val output = ShortArray(totalSamples)

        try {
            recorder.startRecording()
            var offset = 0
            while (offset < totalSamples) {
                val read = recorder.read(output, offset, totalSamples - offset)
                if (read <= 0) break
                offset += read
            }
            output
        } finally {
            recorder.stop()
            recorder.release()
        }
    }
}
