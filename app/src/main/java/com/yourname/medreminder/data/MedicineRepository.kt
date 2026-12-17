package com.yourname.medreminder.data

import kotlinx.coroutines.flow.Flow

class MedicineRepository(private val dao: MedicineDao, private val stockDao: StockDao) {
    val medicines: Flow<List<MedicineWithTimes>> = dao.observeAll()

    fun observe(id: Long): Flow<MedicineWithTimes?> = dao.observeById(id)

    suspend fun get(id: Long): MedicineWithTimes? = dao.getById(id)

    suspend fun save(medicine: Medicine, minutes: List<Int>): Long =
        dao.save(medicine.copy(updatedAt = System.currentTimeMillis()), minutes)

    suspend fun setInitialStock(id: Long, amount: Double) =
        stockDao.setInitialStock(id, amount, System.currentTimeMillis())

    suspend fun delete(id: Long) = dao.markDeleted(id, System.currentTimeMillis())
}
