package ru.rashody.app.data.repo

import ru.rashody.app.data.db.PersonDao
import ru.rashody.app.data.db.entity.Person
import kotlinx.coroutines.flow.Flow

/** Доступ к справочнику «Люди» (кто тратит). */
class PersonRepository(private val dao: PersonDao) {

    fun observeAll(): Flow<List<Person>> = dao.observeAll()

    suspend fun add(person: Person): Long = dao.insert(person)

    suspend fun update(person: Person) = dao.update(person)

    suspend fun delete(person: Person) = dao.delete(person)

    suspend fun getAll(): List<Person> = dao.getAll()

    suspend fun expenseCount(personId: Long): Int = dao.expenseCount(personId)

    suspend fun planCount(personId: Long): Int = dao.planCount(personId)
}
