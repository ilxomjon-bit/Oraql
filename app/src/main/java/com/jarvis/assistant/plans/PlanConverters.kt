package com.jarvis.assistant.plans

import androidx.room.TypeConverter

class PlanConverters {
    @TypeConverter
    fun fromRecurrence(value: PlanRecurrence): String = value.name

    @TypeConverter
    fun toRecurrence(value: String): PlanRecurrence = PlanRecurrence.valueOf(value)
}
