package com.jarvis.assistant.plans

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(entities = [PlanEntity::class], version = 1, exportSchema = false)
@TypeConverters(PlanConverters::class)
abstract class PlanDatabase : RoomDatabase() {
    abstract fun planDao(): PlanDao

    companion object {
        @Volatile
        private var instance: PlanDatabase? = null

        fun getInstance(context: Context): PlanDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    PlanDatabase::class.java,
                    "jarvis_plans.db"
                ).build().also { instance = it }
            }
    }
}
