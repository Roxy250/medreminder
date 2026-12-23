package com.yourname.medreminder.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import org.json.JSONArray
import org.json.JSONObject

data class BackupData(
    val people: List<Person>,
    val medicines: List<Medicine>,
    val times: List<DoseTime>,
    val logs: List<DoseLog>,
    val entries: List<StockEntry>,
)

@Dao
interface BackupDao {
    @Query("SELECT * FROM people") suspend fun people(): List<Person>
    @Query("SELECT * FROM medicines") suspend fun medicines(): List<Medicine>
    @Query("SELECT * FROM dose_times") suspend fun times(): List<DoseTime>
    @Query("SELECT * FROM dose_logs") suspend fun logs(): List<DoseLog>
    @Query("SELECT * FROM stock_entries") suspend fun entries(): List<StockEntry>

    @Query("DELETE FROM stock_entries") suspend fun clearEntries()
    @Query("DELETE FROM dose_logs") suspend fun clearLogs()
    @Query("DELETE FROM dose_times") suspend fun clearTimes()
    @Query("DELETE FROM medicines") suspend fun clearMedicines()
    @Query("DELETE FROM people") suspend fun clearPeople()

    @Insert suspend fun insertPeople(items: List<Person>)
    @Insert suspend fun insertMedicines(items: List<Medicine>)
    @Insert suspend fun insertTimes(items: List<DoseTime>)
    @Insert suspend fun insertLogs(items: List<DoseLog>)
    @Insert suspend fun insertEntries(items: List<StockEntry>)

    @Transaction
    suspend fun snapshot(): BackupData = BackupData(people(), medicines(), times(), logs(), entries())

    /** Replaces everything with the backup, or changes nothing if anything fails. */
    @Transaction
    suspend fun restore(data: BackupData) {
        clearEntries()
        clearLogs()
        clearTimes()
        clearMedicines()
        clearPeople()
        insertPeople(data.people)
        insertMedicines(data.medicines)
        insertTimes(data.times)
        insertLogs(data.logs)
        insertEntries(data.entries)
    }
}

/** Reads and writes the backup file. Plain JSON, no extra library. */
object BackupJson {
    private const val FORMAT = 1

    fun write(data: BackupData): String {
        val root = JSONObject()
        root.put("format", FORMAT)
        root.put("people", JSONArray(data.people.map { JSONObject().put("id", it.id).put("name", it.name) }))
        root.put("medicines", JSONArray(data.medicines.map(::medicine)))
        root.put(
            "times",
            JSONArray(data.times.map { JSONObject().put("id", it.id).put("medicineId", it.medicineId).put("minuteOfDay", it.minuteOfDay) }),
        )
        root.put("logs", JSONArray(data.logs.map(::log)))
        root.put("entries", JSONArray(data.entries.map(::entry)))
        return root.toString()
    }

    fun read(text: String): BackupData {
        val root = JSONObject(text)
        require(root.optInt("format", 0) == FORMAT) { "Unknown backup format" }
        return BackupData(
            people = objects(root, "people").map { Person(it.getLong("id"), it.getString("name")) },
            medicines = objects(root, "medicines").map(::medicine),
            times = objects(root, "times").map { DoseTime(it.getLong("id"), it.getLong("medicineId"), it.getInt("minuteOfDay")) },
            logs = objects(root, "logs").map(::log),
            entries = objects(root, "entries").map(::entry),
        )
    }

    private fun objects(root: JSONObject, key: String): List<JSONObject> {
        val array = root.getJSONArray(key)
        return List(array.length()) { array.getJSONObject(it) }
    }

    private fun JSONObject.long(key: String): Long? = if (isNull(key)) null else getLong(key)
    private fun JSONObject.double(key: String): Double? = if (isNull(key)) null else getDouble(key)
    private fun JSONObject.string(key: String): String? = if (isNull(key)) null else getString(key)

    private fun medicine(m: Medicine) = JSONObject()
        .put("id", m.id).put("uuid", m.uuid).put("name", m.name).put("strength", m.strength)
        .put("dose", m.dose).put("foodNote", m.foodNote.name).put("startDate", m.startDate)
        .putOpt("endDate", m.endDate).put("updatedAt", m.updatedAt).put("isDeleted", m.isDeleted)
        .putOpt("doseAmount", m.doseAmount).putOpt("doseForm", m.doseForm?.name)
        .putOpt("stock", m.stock).putOpt("refillAt", m.refillAt).putOpt("genericName", m.genericName)
        .put("personId", m.personId).put("isPaused", m.isPaused)
        .putOpt("expiryDate", m.expiryDate).putOpt("note", m.note)

    private fun medicine(o: JSONObject) = Medicine(
        id = o.getLong("id"),
        uuid = o.getString("uuid"),
        name = o.getString("name"),
        strength = o.getString("strength"),
        dose = o.getString("dose"),
        foodNote = FoodNote.valueOf(o.getString("foodNote")),
        startDate = o.getLong("startDate"),
        endDate = o.long("endDate"),
        updatedAt = o.getLong("updatedAt"),
        isDeleted = o.getBoolean("isDeleted"),
        doseAmount = o.double("doseAmount"),
        doseForm = o.string("doseForm")?.let(DoseForm::valueOf),
        stock = o.double("stock"),
        refillAt = o.double("refillAt"),
        genericName = o.string("genericName"),
        personId = o.optLong("personId", 1),
        isPaused = o.optBoolean("isPaused", false),
        expiryDate = o.long("expiryDate"),
        note = o.string("note"),
    )

    private fun log(l: DoseLog) = JSONObject()
        .put("id", l.id).put("medicineId", l.medicineId).put("date", l.date)
        .put("minuteOfDay", l.minuteOfDay).put("scheduledAt", l.scheduledAt)
        .put("medicineName", l.medicineName).put("dose", l.dose).putOpt("givenAt", l.givenAt)
        .put("alarmAt", l.alarmAt).putOpt("nextRingAt", l.nextRingAt).put("rings", l.rings)
        .putOpt("undoneAt", l.undoneAt)

    private fun log(o: JSONObject) = DoseLog(
        id = o.getLong("id"),
        medicineId = o.getLong("medicineId"),
        date = o.getLong("date"),
        minuteOfDay = o.getInt("minuteOfDay"),
        scheduledAt = o.getLong("scheduledAt"),
        medicineName = o.getString("medicineName"),
        dose = o.getString("dose"),
        givenAt = o.long("givenAt"),
        alarmAt = o.getLong("alarmAt"),
        nextRingAt = o.long("nextRingAt"),
        rings = o.getInt("rings"),
        undoneAt = o.long("undoneAt"),
    )

    private fun entry(e: StockEntry) = JSONObject()
        .put("id", e.id).put("medicineId", e.medicineId).put("at", e.at).put("type", e.type.name)
        .put("delta", e.delta).put("balanceAfter", e.balanceAfter)
        .putOpt("doseLogId", e.doseLogId).putOpt("note", e.note)

    private fun entry(o: JSONObject) = StockEntry(
        id = o.getLong("id"),
        medicineId = o.getLong("medicineId"),
        at = o.getLong("at"),
        type = StockEntryType.valueOf(o.getString("type")),
        delta = o.getDouble("delta"),
        balanceAfter = o.getDouble("balanceAfter"),
        doseLogId = o.long("doseLogId"),
        note = o.string("note"),
    )
}
