package com.yourname.medreminder.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

/** A person being looked after. A blank name shows as "Main person". */
@Entity(tableName = "people")
data class Person(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
)

@Dao
interface PersonDao {
    @Query("SELECT * FROM people ORDER BY id")
    fun observeAll(): Flow<List<Person>>

    @Insert
    suspend fun insert(person: Person): Long

    @Query("UPDATE people SET name = :name WHERE id = :id")
    suspend fun rename(id: Long, name: String)

    @Query("SELECT COUNT(*) FROM people")
    suspend fun count(): Int

    @Query("SELECT COUNT(*) FROM medicines WHERE personId = :id AND isDeleted = 0")
    suspend fun medicineCount(id: Long): Int

    @Query("DELETE FROM people WHERE id = :id")
    suspend fun delete(id: Long)
}

class PeopleStore(private val dao: PersonDao, private val prefs: UiPrefs) {
    val people: Flow<List<Person>> = dao.observeAll()

    /** The chosen person, or the first one if the choice no longer exists. */
    val selectedId: Flow<Long> = combine(dao.observeAll(), prefs.personId) { people, id ->
        people.firstOrNull { it.id == id }?.id ?: people.firstOrNull()?.id ?: 1L
    }

    suspend fun select(id: Long) = prefs.setPerson(id)

    suspend fun add(name: String): Long {
        val id = dao.insert(Person(name = name.trim()))
        prefs.setPerson(id)
        return id
    }

    suspend fun rename(id: Long, name: String) = dao.rename(id, name.trim())

    /** Only a person with no medicines can be removed, and never the last one. */
    suspend fun delete(id: Long): Boolean {
        if (dao.count() <= 1 || dao.medicineCount(id) > 0) return false
        dao.delete(id)
        return true
    }
}
