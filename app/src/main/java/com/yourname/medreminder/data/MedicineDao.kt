package com.yourname.medreminder.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface MedicineDao {
    @Transaction
    @Query("SELECT * FROM medicines WHERE isDeleted = 0 ORDER BY name COLLATE NOCASE")
    fun observeAll(): Flow<List<MedicineWithTimes>>

    @Transaction
    @Query("SELECT * FROM medicines WHERE isDeleted = 0")
    suspend fun getAll(): List<MedicineWithTimes>

    @Transaction
    @Query("SELECT * FROM medicines WHERE id = :id AND isDeleted = 0")
    suspend fun getById(id: Long): MedicineWithTimes?

    @Transaction
    @Query("SELECT * FROM medicines WHERE id = :id AND isDeleted = 0")
    fun observeById(id: Long): Flow<MedicineWithTimes?>

    @Query("SELECT stock FROM medicines WHERE id = :id")
    suspend fun stockOf(id: Long): Double?

    @Insert
    suspend fun insert(medicine: Medicine): Long

    @Update
    suspend fun update(medicine: Medicine)

    @Insert
    suspend fun insertTimes(times: List<DoseTime>)

    @Query("DELETE FROM dose_times WHERE medicineId = :medicineId")
    suspend fun deleteTimes(medicineId: Long)

    @Query("UPDATE medicines SET isPaused = :paused, updatedAt = :now WHERE id = :id")
    suspend fun setPaused(id: Long, paused: Boolean, now: Long)

    @Query("UPDATE medicines SET isDeleted = 1, updatedAt = :now WHERE id = :id")
    suspend fun markDeleted(id: Long, now: Long)

    @Transaction
    suspend fun save(medicine: Medicine, minutes: List<Int>): Long {
        val id = if (medicine.id == 0L) {
            insert(medicine.copy(stock = null))
        } else {
            // Stock changes only through the stock ledger, so an edit can never overwrite it.
            update(medicine.copy(stock = stockOf(medicine.id)))
            medicine.id
        }
        deleteTimes(id)
        insertTimes(minutes.distinct().map { DoseTime(medicineId = id, minuteOfDay = it) })
        return id
    }
}
