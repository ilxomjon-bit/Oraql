package com.jarvis.assistant.voice

import kotlin.math.sqrt

/**
 * Embedding vektorlari ustida umumiy amallar — qaysi extractor (spektral
 * yoki TFLite) ishlatilishidan qat'iy nazar bir xil ishlaydi.
 */
object EmbeddingMath {

    fun cosineSimilarity(a: FloatArray, b: FloatArray): Float {
        if (a.size != b.size) return 0f
        var dot = 0f
        for (i in a.indices) dot += a[i] * b[i]
        // a va b allaqachon normalize() orqali birlik uzunlikka keltirilgan,
        // shuning uchun dot = cosine similarity.
        return dot
    }

    fun average(embeddings: List<FloatArray>): FloatArray {
        if (embeddings.isEmpty()) return FloatArray(0)
        val size = embeddings[0].size
        val sum = FloatArray(size)
        embeddings.forEach { emb -> for (i in 0 until size) sum[i] = sum[i] + emb[i] }
        val count = embeddings.size.toFloat()
        for (i in 0 until size) sum[i] = sum[i] / count
        return normalize(sum)
    }

    fun normalize(vector: FloatArray): FloatArray {
        var sumSquares = 0.0
        for (v in vector) sumSquares += v.toDouble() * v.toDouble()
        val norm = sqrt(sumSquares).toFloat()
        if (norm < 1e-6f) return vector
        return FloatArray(vector.size) { vector[it] / norm }
    }
}
