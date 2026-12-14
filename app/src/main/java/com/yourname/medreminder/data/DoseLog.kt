package com.yourname.medreminder.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

/**
 * One row per dose that became due. Name and dose are copied, so later edits
 * do not rewrite history. Given, late and missed are derived from
 * [scheduledAt] and [givenAt].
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
)

@Dao
interface DoseLogDao {
    /** Returns -1 if this dose is already recorded. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(log: DoseLog): Long

    @Query("UPDATE dose_logs SET givenAt = :at WHERE id = :id AND givenAt IS NULL")
    suspend fun markGiven(id: Long, at: Long): Int

    // updatedAt is left alone: it marks when the schedule was last edited.
    @Query(
        "UPDATE medicines SET stock = MAX(stock - doseAmount, 0) " +
            "WHERE id = (SELECT medicineId FROM dose_logs WHERE id = :logId) " +
            "AND stock IS NOT NULL AND doseAmount IS NOT NULL",
    )
    suspend fun takeFromStock(logId: Long)

    @Query("SELECT medicineId FROM dose_logs WHERE id = :logId")
    suspend fun medicineIdOf(logId: Long): Long?

    /** Marks the dose and reduces stock together, only once per dose. */
    @Transaction
    suspend fun give(logId: Long, at: Long): Boolean {
        if (markGiven(logId, at) == 0) return false
        takeFromStock(logId)
        return true
    }

    @Query(
        "SELECT dose_logs.* FROM dose_logs " +
            "INNER JOIN medicines ON medicines.id = dose_logs.medicineId " +
            "WHERE dose_logs.givenAt IS NULL AND medicines.isDeleted = 0 " +
            "ORDER BY dose_logs.scheduledAt DESC LIMIT 50",
    )
    fun observePending(): Flow<List<DoseLog>>

    @Query("SELECT id FROM dose_logs WHERE medicineId = :medicineId AND givenAt IS NULL")
    suspend fun pendingIds(medicineId: Long): List<Long>
}
