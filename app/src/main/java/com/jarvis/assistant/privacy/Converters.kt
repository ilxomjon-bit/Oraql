package com.jarvis.assistant.privacy

import androidx.room.TypeConverter
import com.jarvis.assistant.permission.RiskLevel

/** Room enum'larni to'g'ridan-to'g'ri saqlay olmaydi — nomga o'girib saqlaymiz. */
class Converters {
    @TypeConverter
    fun fromRiskLevel(value: RiskLevel): String = value.name

    @TypeConverter
    fun toRiskLevel(value: String): RiskLevel = RiskLevel.valueOf(value)
}
