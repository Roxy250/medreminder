package com.yourname.medreminder.data

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import java.util.UUID

enum class FoodNote { NONE, BEFORE_FOOD, WITH_FOOD, AFTER_FOOD, EMPTY_STOMACH }

/**
 * Dates are stored as epoch days (a calendar date with no time zone).
 * [uuid], [updatedAt] and [isDeleted] are for backup and sync in Stage 5,
 * and so that deleting a medicine never erases its history.
 */
@Entity(tableName = "medicines", indices = [Index(value = ["uuid"], unique = true)])
data class Medicine(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val uuid: String = UUID.randomUUID().toString(),
    val name: String,
    val strength: String,
    val dose: String,
    val foodNote: FoodNote,
    val startDate: Long,
    val endDate: Long?,
    val updatedAt: Long = System.currentTimeMillis(),
    val isDeleted: Boolean = false,
)

/** A wall-clock time, so it follows the device time zone automatically. */
@Entity(
    tableName = "dose_times",
    foreignKeys = [
        ForeignKey(
            entity = Medicine::class,
            parentColumns = ["id"],
            childColumns = ["medicineId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["medicineId", "minuteOfDay"], unique = true)],
)
data class DoseTime(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val medicineId: Long,
    val minuteOfDay: Int,
)

data class MedicineWithTimes(
    @Embedded val medicine: Medicine,
    @Relation(parentColumn = "id", entityColumn = "medicineId")
    val times: List<DoseTime>,
) {
    val sortedMinutes: List<Int> get() = times.map { it.minuteOfDay }.sorted()
}
