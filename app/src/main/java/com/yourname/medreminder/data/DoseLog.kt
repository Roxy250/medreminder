package com.yourname.medreminder.data

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/**
 * One row per dose that became due. Name and dose are copied, so later edits
 * do not rewrite history. Status: assumed given (default), confirmed given
 * ([givenAt] set) or not given ([undoneAt] set, stock returned).
 */
@Entity(
    tableName = "dose_logs",
    indices = [Index(value = ["medicineId", "date", "minuteOfDay"], unique = true)],
)
data class DoseLog(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val medicineId: Long,
    val date: Long,
    val minuteOfDay: Int,
    val scheduledAt: Long,
    val medicineName: String,
    val dose: String,
    val givenAt: Long? = null,
    /** Deadline after which the missed-dose alarm may ring. */
    @ColumnInfo(defaultValue = "0") val alarmAt: Long = 0,
    /** When to ring next, or null if no more ringing is planned. */
    val nextRingAt: Long? = null,
    @ColumnInfo(defaultValue = "0") val rings: Int = 0,
    val undoneAt: Long? = null,
)

private const val PENDING =
    "FROM dose_logs INNER JOIN medicines ON medicines.id = dose_logs.medicineId " +
        "WHERE dose_logs.givenAt IS NULL AND dose_logs.undoneAt IS NULL AND medicines.isDeleted = 0"

@Dao
interface DoseLogDao {
    /** Confirms a dose. Stock was already taken when the dose fell due. */
    @Query("UPDATE dose_logs SET givenAt = :at, nextRingAt = NULL WHERE id = :id AND givenAt IS NULL AND undoneAt IS NULL")
    suspend fun markGiven(id: Long, at: Long): Int

    @Query("SELECT dose_logs.* $PENDING ORDER BY dose_logs.scheduledAt DESC LIMIT 50")
    fun observePending(): Flow<List<DoseLog>>

    @Query("SELECT dose_logs.* $PENDING AND dose_logs.scheduledAt > :since ORDER BY dose_logs.scheduledAt")
    suspend fun pendingSince(since: Long): List<DoseLog>

    @Query("SELECT dose_logs.* $PENDING AND dose_logs.nextRingAt <= :now ORDER BY dose_logs.scheduledAt")
    suspend fun readyToRing(now: Long): List<DoseLog>

    @Query("SELECT MIN(dose_logs.nextRingAt) $PENDING")
    suspend fun nextRing(): Long?

    @Query("UPDATE dose_logs SET nextRingAt = :next, rings = :rings WHERE id = :id")
    suspend fun setRing(id: Long, next: Long?, rings: Int)

    @Query("SELECT * FROM dose_logs WHERE date = :date")
    fun observeForDate(date: Long): Flow<List<DoseLog>>

    @Query("SELECT * FROM dose_logs WHERE date >= :since")
    fun observeSince(since: Long): Flow<List<DoseLog>>

    @Query("SELECT id FROM dose_logs WHERE medicineId = :medicineId AND givenAt IS NULL AND undoneAt IS NULL")
    suspend fun pendingIds(medicineId: Long): List<Long>
}
