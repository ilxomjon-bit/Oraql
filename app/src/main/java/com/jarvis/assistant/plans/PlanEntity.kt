package com.jarvis.assistant.plans

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Foydalanuvchining bitta rejasi — ovoz orqali ("ertaga soat 9da ... yoz")
 * yoki qo'lda qo'shilgan. Faqat qurilmada (Room) saqlanadi, hech qayerga
 * yuborilmaydi. Takrorlanadigan rejalar uchun har safar bajarilgandan
 * keyin [nextTriggerMillis] keyingi vaqtga siljitiladi (PlanScheduler.kt).
 */
@Entity(tableName = "plans")
data class PlanEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    val title: String,

    @ColumnInfo(name = "trigger_millis")
    val triggerMillis: Long,

    @ColumnInfo(name = "recurrence")
    val recurrence: PlanRecurrence = PlanRecurrence.NONE,

    @ColumnInfo(name = "reminder_minutes_before")
    val reminderMinutesBefore: Int = 10,

    @ColumnInfo(name = "completed")
    val completed: Boolean = false,

    @ColumnInfo(name = "created_at_millis")
    val createdAtMillis: Long = System.currentTimeMillis()
)
