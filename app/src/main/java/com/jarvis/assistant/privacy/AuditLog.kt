package com.jarvis.assistant.privacy

import android.content.Context
import com.jarvis.assistant.permission.RiskLevel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Har bir so'ralgan/bajarilgan amalning ko'rsatish uchun qulay shakli —
 * Room'ning AuditEntryEntity'sidan farqli, vaqt allaqachon o'qiladigan
 * matn ko'rinishida ("yyyy-MM-dd HH:mm:ss").
 */
data class AuditEntry(
    val timestamp: String,
    val action: String,
    val riskLevel: RiskLevel,
    val approved: Boolean,
    val leftDevice: Boolean
)

/**
 * Amallar tarixini Room orqali qurilma ichida DOIMIY saqlaydi (jarayon
 * o'ldirilsa ham yo'qolmaydi) — hech qayerga yuborilmaydi, faqat
 * MainActivity'ning "Tarix" ekrani uchun.
 *
 * record() endi `context` talab qiladi (bazaga yozish uchun), shuning uchun
 * ConsentManager uni o'zidagi context bilan chaqiradi.
 */
object AuditLog {

    private val formatter = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)

    suspend fun record(
        context: Context,
        action: String,
        riskLevel: RiskLevel,
        approved: Boolean,
        leftDevice: Boolean
    ) {
        val dao = AuditDatabase.getInstance(context).auditDao()
        dao.insert(
            AuditEntryEntity(
                timestampMillis = System.currentTimeMillis(),
                action = action,
                riskLevel = riskLevel,
                approved = approved,
                leftDevice = leftDevice
            )
        )
    }

    suspend fun all(context: Context): List<AuditEntry> =
        AuditDatabase.getInstance(context).auditDao().getAll().map { it.toAuditEntry() }

    /** "Tarix" ekrani shu Flow'ga obuna bo'lsa, yangi yozuv qo'shilganda avtomatik yangilanadi. */
    fun observeAll(context: Context): Flow<List<AuditEntry>> =
        AuditDatabase.getInstance(context).auditDao().observeAll()
            .map { entities -> entities.map { it.toAuditEntry() } }

    suspend fun clear(context: Context) {
        AuditDatabase.getInstance(context).auditDao().clearAll()
    }

    private fun AuditEntryEntity.toAuditEntry() = AuditEntry(
        timestamp = formatter.format(Date(timestampMillis)),
        action = action,
        riskLevel = riskLevel,
        approved = approved,
        leftDevice = leftDevice
    )
}
