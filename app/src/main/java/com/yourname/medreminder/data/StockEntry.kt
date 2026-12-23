package com.yourname.medreminder.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Transaction
import kotlin.math.abs
import kotlinx.coroutines.flow.Flow

enum class StockEntryType { INITIAL, DOSE, DOSE_UNDONE, ADJUSTMENT, REFILL }

/**
 * The stock ledger. Every change to a medicine's stock adds a row here and is
 * never edited or deleted, so the history can always be read back.
 * [delta] is what actually changed (negative for a dose taken from stock).
 */
@Entity(tableName = "stock_entries", indices = [Index("medicineId")])
data class StockEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val medicineId: Long,
    val at: Long,
    val type: StockEntryType,
    val delta: Double,
    val balanceAfter: Double,
    val doseLogId: Long? = null,
    val note: String? = null,
)

data class DueResult(val logId: Long, val becameLow: Boolean)

/**
 * All stock changes go through here, each inside one transaction, so a dose can
 * never be deducted twice and the ledger always adds up to the stock.
 */
@Dao
interface StockDao {
    @Query("SELECT * FROM medicines WHERE id = :id")
    suspend fun medicine(id: Long): Medicine?

    @Query("UPDATE medicines SET stock = :stock WHERE id = :id")
    suspend fun setStock(id: Long, stock: Double)

    @Insert
    suspend fun insertEntry(entry: StockEntry): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertLog(log: DoseLog): Long

    @Query("SELECT medicineId FROM dose_logs WHERE id = :logId")
    suspend fun medicineIdOfLog(logId: Long): Long?

    @Query("SELECT -delta FROM stock_entries WHERE doseLogId = :logId AND type = 'DOSE' ORDER BY id DESC LIMIT 1")
    suspend fun lastTaken(logId: Long): Double?

    @Query("SELECT delta FROM stock_entries WHERE doseLogId = :logId AND type = 'DOSE_UNDONE' ORDER BY id DESC LIMIT 1")
    suspend fun lastReturned(logId: Long): Double?

    @Query("UPDATE dose_logs SET undoneAt = :now, givenAt = NULL, nextRingAt = NULL WHERE id = :logId AND undoneAt IS NULL")
    suspend fun markUndone(logId: Long, now: Long): Int

    @Query("UPDATE dose_logs SET undoneAt = NULL, givenAt = :now WHERE id = :logId AND undoneAt IS NOT NULL")
    suspend fun markRedone(logId: Long, now: Long): Int

    @Query("SELECT * FROM stock_entries WHERE medicineId = :medicineId ORDER BY id DESC LIMIT 50")
    fun observeHistory(medicineId: Long): Flow<List<StockEntry>>

    @Query("SELECT * FROM dose_logs WHERE medicineId = :medicineId ORDER BY scheduledAt DESC LIMIT 6")
    fun observeRecentDoses(medicineId: Long): Flow<List<DoseLog>>

    /** Changes the stock and records it. A deduction never goes below zero. Returns the change made. */
    @Transaction
    suspend fun applyDelta(medicineId: Long, delta: Double, type: StockEntryType, at: Long, doseLogId: Long?): Double {
        val before = medicine(medicineId)?.stock ?: return 0.0
        val applied = if (delta < 0) -minOf(before, -delta) else delta
        if (applied == 0.0) return 0.0
        val after = Math.round((before + applied) * 1000) / 1000.0
        setStock(medicineId, after)
        insertEntry(StockEntry(medicineId = medicineId, at = at, type = type, delta = applied, balanceAfter = after, doseLogId = doseLogId))
        return applied
    }

    @Transaction
    suspend fun setInitialStock(medicineId: Long, amount: Double, now: Long) {
        setStock(medicineId, amount)
        insertEntry(StockEntry(medicineId = medicineId, at = now, type = StockEntryType.INITIAL, delta = amount, balanceAfter = amount))
    }

    /** A dose became due: record it once and take it from stock (assumed given). */
    @Transaction
    suspend fun recordDue(log: DoseLog): DueResult? {
        val id = insertLog(log)
        if (id == -1L) return null
        val m = medicine(log.medicineId)
        val amount = m?.doseAmount
        val before = m?.stock
        var low = false
        if (m != null && amount != null && amount > 0 && before != null) {
            applyDelta(m.id, -amount, StockEntryType.DOSE, log.scheduledAt, id)
            val after = medicine(m.id)?.stock
            val threshold = m.refillAt
            low = threshold != null && after != null && before > threshold && after <= threshold
        }
        return DueResult(id, low)
    }

    /** The dose was not given after all: put exactly what was taken back. */
    @Transaction
    suspend fun markNotGiven(logId: Long, now: Long): Boolean {
        if (markUndone(logId, now) == 0) return false
        val refund = lastTaken(logId) ?: return true
        val medicineId = medicineIdOfLog(logId) ?: return true
        applyDelta(medicineId, refund, StockEntryType.DOSE_UNDONE, now, logId)
        return true
    }

    /** Reverses a "not given": take the same amount out again, now confirmed. */
    @Transaction
    suspend fun markGivenAfterAll(logId: Long, now: Long): Boolean {
        if (markRedone(logId, now) == 0) return false
        val amount = lastReturned(logId) ?: return true
        val medicineId = medicineIdOfLog(logId) ?: return true
        applyDelta(medicineId, -amount, StockEntryType.DOSE, now, logId)
        return true
    }

    /** New medicine bought: adds to the stock (or starts it) and records it. */
    @Transaction
    suspend fun addStock(medicineId: Long, amount: Double, now: Long) {
        if (medicine(medicineId) == null) return
        if (medicine(medicineId)?.stock == null) {
            setInitialStock(medicineId, amount, now)
        } else {
            applyDelta(medicineId, amount, StockEntryType.REFILL, now, null)
        }
    }

    /** Sets the stock to a physical count and keeps the difference in the ledger. */
    @Transaction
    suspend fun reconcile(medicineId: Long, counted: Double, now: Long) {
        val before = medicine(medicineId)?.stock
        if (medicine(medicineId) == null) return
        if (before == null) {
            setInitialStock(medicineId, counted, now)
            return
        }
        val delta = counted - before
        if (abs(delta) < 0.0005) {
            insertEntry(StockEntry(medicineId = medicineId, at = now, type = StockEntryType.ADJUSTMENT, delta = 0.0, balanceAfter = before))
        } else {
            applyDelta(medicineId, delta, StockEntryType.ADJUSTMENT, now, null)
        }
    }
}
