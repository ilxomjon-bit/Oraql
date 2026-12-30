package com.jarvis.assistant.privacy

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface AuditDao {
    @Insert
    suspend fun insert(entry: AuditEntryEntity)

    /** Eng yangisi birinchi — "Tarix" ekranida yuqoridan pastga xronologik. */
    @Query("SELECT * FROM audit_entries ORDER BY timestamp_millis DESC")
    suspend fun getAll(): List<AuditEntryEntity>

    /** UI tomonda jonli ("Tarix" ekrani yozuv qo'shilganda avtomatik yangilanishi uchun). */
    @Query("SELECT * FROM audit_entries ORDER BY timestamp_millis DESC")
    fun observeAll(): Flow<List<AuditEntryEntity>>

    @Query("DELETE FROM audit_entries")
    suspend fun clearAll()
}
