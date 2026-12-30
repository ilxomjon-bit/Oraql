package com.jarvis.assistant.privacy

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.jarvis.assistant.permission.RiskLevel

/**
 * Har bir so'ralgan/bajarilgan amalning Room jadvalidagi yozuvi.
 * Faqat qurilma ichidagi mahalliy bazada saqlanadi — hech qayerga
 * yuborilmaydi va foydalanuvchi "Tarix" ekranida o'zi ko'rishi uchun.
 */
@Entity(tableName = "audit_entries")
data class AuditEntryEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    @ColumnInfo(name = "timestamp_millis")
    val timestampMillis: Long,

    val action: String,

    @ColumnInfo(name = "risk_level")
    val riskLevel: RiskLevel,

    val approved: Boolean,

    @ColumnInfo(name = "left_device")
    val leftDevice: Boolean
)
