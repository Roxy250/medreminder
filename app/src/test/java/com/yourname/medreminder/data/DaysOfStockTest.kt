package com.yourname.medreminder.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DaysOfStockTest {
    private fun medicine(stock: Double?, amount: Double?, times: Int): MedicineWithTimes {
        val m = Medicine(
            id = 1,
            name = "Test",
            strength = "",
            dose = "",
            foodNote = FoodNote.NONE,
            startDate = 0,
            endDate = null,
            doseAmount = amount,
            stock = stock,
        )
        return MedicineWithTimes(m, List(times) { DoseTime(medicineId = 1, minuteOfDay = 480 + it * 60) })
    }

    @Test
    fun thirtyTabletsTwiceADay() {
        assertEquals(15, medicine(30.0, 1.0, 2).daysOfStockLeft())
        // 28 after one day, 24 after three.
        assertEquals(14, medicine(28.0, 1.0, 2).daysOfStockLeft())
        assertEquals(12, medicine(24.0, 1.0, 2).daysOfStockLeft())
    }

    @Test
    fun wholeDaysOnly() {
        assertEquals(14, medicine(29.0, 1.0, 2).daysOfStockLeft())
        assertEquals(0, medicine(1.0, 1.0, 2).daysOfStockLeft())
    }

    @Test
    fun unknownWhenNotTrackedOrNoTimes() {
        assertNull(medicine(null, 1.0, 2).daysOfStockLeft())
        assertNull(medicine(10.0, 1.0, 0).daysOfStockLeft())
        assertNull(medicine(10.0, null, 2).daysOfStockLeft())
    }

    @Test
    fun lowStockUsesBuyLevel() {
        val low = medicine(5.0, 1.0, 2).medicine.copy(refillAt = 6.0)
        assertEquals(true, low.isLowStock)
        assertEquals(false, low.copy(refillAt = 4.0).isLowStock)
        assertEquals(false, low.copy(refillAt = null).isLowStock)
    }
}
