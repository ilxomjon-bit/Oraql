package com.jarvis.assistant.plans

import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class CalendarEvent(
    val title: String,
    val startMillis: Long,
    val endMillis: Long
)

/**
 * Qurilmadagi taqvim ilovasi (odatda Google Calendar) voqealarini FAQAT
 * o'qiydi — hech qachon yozmaydi, o'chirmaydi yoki o'zgartirmaydi.
 * READ_CALENDAR runtime ruxsati berilmagan bo'lsa, bo'sh ro'yxat qaytaradi
 * (xato tashlamaydi) — PlanManager shu holatni ham tabiiy qabul qiladi.
 */
object CalendarReader {

    fun hasPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(
            context, android.Manifest.permission.READ_CALENDAR
        ) == PackageManager.PERMISSION_GRANTED

    suspend fun getEvents(context: Context, fromMillis: Long, toMillis: Long): List<CalendarEvent> =
        withContext(Dispatchers.IO) {
            if (!hasPermission(context)) return@withContext emptyList()

            val events = mutableListOf<CalendarEvent>()
            val uri = CalendarContract.Instances.CONTENT_URI.buildUpon()
                .appendPath(fromMillis.toString())
                .appendPath(toMillis.toString())
                .build()
            val projection = arrayOf(
                CalendarContract.Instances.TITLE,
                CalendarContract.Instances.BEGIN,
                CalendarContract.Instances.END
            )
            try {
                context.contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
                    val titleIdx = cursor.getColumnIndex(CalendarContract.Instances.TITLE)
                    val beginIdx = cursor.getColumnIndex(CalendarContract.Instances.BEGIN)
                    val endIdx = cursor.getColumnIndex(CalendarContract.Instances.END)
                    while (cursor.moveToNext()) {
                        events.add(
                            CalendarEvent(
                                title = cursor.getString(titleIdx) ?: "(nomsiz voqea)",
                                startMillis = cursor.getLong(beginIdx),
                                endMillis = cursor.getLong(endIdx)
                            )
                        )
                    }
                }
            } catch (e: SecurityException) {
                // Ruxsat berilgan deb o'ylangan bo'lsa-da, ba'zi OEM'larda
                // kechikib bekor qilingan bo'lishi mumkin — jim bo'sh qaytamiz.
                return@withContext emptyList()
            }
            events.sortedBy { it.startMillis }
        }
}
