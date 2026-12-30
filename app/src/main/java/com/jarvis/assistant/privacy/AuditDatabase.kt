package com.jarvis.assistant.privacy

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(entities = [AuditEntryEntity::class], version = 1, exportSchema = false)
@TypeConverters(Converters::class)
abstract class AuditDatabase : RoomDatabase() {
    abstract fun auditDao(): AuditDao

    companion object {
        @Volatile
        private var instance: AuditDatabase? = null

        fun getInstance(context: Context): AuditDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AuditDatabase::class.java,
                    "jarvis_audit_log.db"
                ).build().also { instance = it }
            }
    }
}
