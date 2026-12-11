package net.everythingyuan.terminalcalendar.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update

data class DayCountRow(
    val dateIso: String,
    val total: Int,
)

@Dao
interface EventDao {

    @Query(
        """
        SELECT * FROM calendar_events
        WHERE dateIso = :dateIso
        ORDER BY isDone ASC, isAllDay DESC, COALESCE(startMinute, 0) ASC, id ASC
        """
    )
    suspend fun getByDate(dateIso: String): List<EventEntity>

    @Query(
        """
        SELECT * FROM calendar_events
        WHERE dateIso >= :startIso AND dateIso <= :endIso
        ORDER BY dateIso ASC, isAllDay DESC, COALESCE(startMinute, 0) ASC, id ASC
        """
    )
    suspend fun getInRange(startIso: String, endIso: String): List<EventEntity>

    @Query(
        """
        SELECT dateIso, COUNT(*) as total FROM calendar_events
        WHERE dateIso >= :startIso AND dateIso <= :endIso
        GROUP BY dateIso
        """
    )
    suspend fun getCountsInRange(startIso: String, endIso: String): List<DayCountRow>

    @Query(
        """
        SELECT MIN(dateIso) FROM calendar_events
        WHERE dateIso > :dateIso AND isDone = 0
        """
    )
    suspend fun getNextPendingDateAfter(dateIso: String): String?

    @Query("SELECT * FROM calendar_events WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): EventEntity?

    @Query("SELECT COUNT(*) FROM calendar_events")
    suspend fun getAllCount(): Int

    @Query("SELECT COUNT(*) FROM calendar_events WHERE isDone = 1")
    suspend fun getCompletedCount(): Int

    @Query("SELECT * FROM calendar_events WHERE reminderMinutesBefore >= 0 AND isDone = 0")
    suspend fun getActiveReminderEvents(): List<EventEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(event: EventEntity): Long

    @Update
    suspend fun update(event: EventEntity)

    @Query("DELETE FROM calendar_events WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("UPDATE calendar_events SET isDone = :done WHERE id = :id")
    suspend fun setDone(id: Long, done: Boolean)

    @Query("DELETE FROM calendar_events WHERE isDone = 1")
    suspend fun deleteCompleted(): Int

    @Query("DELETE FROM calendar_events")
    suspend fun deleteAll(): Int
}
