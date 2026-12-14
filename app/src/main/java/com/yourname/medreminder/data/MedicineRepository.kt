package com.yourname.medreminder.data

import kotlinx.coroutines.flow.Flow

class MedicineRepository(private val dao: MedicineDao) {
    val medicines: Flow<List<MedicineWithTimes>> = dao.observeAll()

    suspend fun get(id: Long): MedicineWithTimes? = dao.getById(id)

    suspend fun save(medicine: Medicine, minutes: List<Int>): Long =
        dao.save(medicine.copy(updatedAt = System.currentTimeMillis()), minutes)

    suspend fun delete(id: Long) = dao.markDeleted(id, System.currentTimeMillis())
}
