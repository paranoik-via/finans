package ru.rashody.app.data.export

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Формат резервной копии: версия 2 добавила справочник «Люди» и отметку
 * personId у расходов, версия 3 — планы. Файлы версий 1 и 2 должны
 * читаться как раньше — без людей, отметок и планов.
 */
class ExportSnapshotTest {

    private val json = Json { ignoreUnknownKeys = true; prettyPrint = true }

    @Test
    fun v3_roundTrip_keepsPersonsAndPlans() {
        val snapshot = ExportSnapshot(
            startingBalance = 100_000,
            categories = listOf(CategoryDto(1, "Обучение", 0, "📚")),
            persons = listOf(
                PersonDto(1, "Сын", "👦"),
                PersonDto(2, "Я", "🙂")
            ),
            expenses = listOf(
                ExpenseDto(id = 10, amount = 12_345, categoryId = 1, date = 100, note = "Английский", personId = 1),
                ExpenseDto(id = 11, amount = 500, categoryId = 1, date = 200, note = null, personId = null)
            ),
            planned = listOf(
                PlannedDto(id = 20, amount = 5000, categoryId = 1, date = 300, periodicity = "MONTHLY", note = "Секция", personId = 1),
                PlannedDto(id = 21, amount = 999, categoryId = 1, date = 400, periodicity = "ONCE", note = null, personId = null)
            )
        )
        val restored = json.decodeFromString(
            ExportSnapshot.serializer(),
            json.encodeToString(snapshot)
        )
        assertEquals(3, restored.version)
        assertEquals(2, restored.persons.size)
        assertEquals("Сын", restored.persons[0].name)
        assertEquals(1L, restored.expenses[0].personId)
        assertNull(restored.expenses[1].personId)
        assertEquals(2, restored.planned.size)
        assertEquals("MONTHLY", restored.planned[0].periodicity)
        assertEquals(1L, restored.planned[0].personId)
        assertNull(restored.planned[1].personId)
        assertEquals(snapshot, restored)
    }

    @Test
    fun v1_file_loadsWithoutPersons() {
        val v1File = """
            {
                "version": 1,
                "startingBalance": 10000,
                "categories": [{ "id": 1, "name": "Продукты", "color": -1032561, "emoji": "🍎" }],
                "expenses": [
                    { "id": 1, "amount": 12345, "categoryId": 1, "date": 100, "note": "Хлеб" },
                    { "id": 2, "amount": 500, "categoryId": 1, "date": 200 }
                ]
            }
        """.trimIndent()
        val restored = json.decodeFromString(
            ExportSnapshot.serializer(),
            v1File
        )
        assertEquals(1, restored.version)
        assertTrue(restored.persons.isEmpty())
        assertNull(restored.expenses[0].personId)
        assertNull(restored.expenses[1].personId)
        assertEquals("Хлеб", restored.expenses[0].note)
        assertTrue(restored.planned.isEmpty())
    }

    @Test
    fun v2_fileWithEmptyPersons_loads() {
        val file = """
            {
                "version": 2,
                "startingBalance": 0,
                "categories": [],
                "persons": [],
                "expenses": [],
                "planned": [
                    { "id": 1, "amount": 100, "categoryId": 1, "date": 5, "periodicity": "WEEKLY" }
                ]
            }
        """.trimIndent()
        val restored = json.decodeFromString(
            ExportSnapshot.serializer(),
            file
        )
        assertEquals(2, restored.version)
        assertTrue(restored.persons.isEmpty())
        assertTrue(restored.expenses.isEmpty())
        // Файл версии 2 умеет содержать планы, если их туда добавили руками:
        // чтение не должно их терять.
        assertEquals(1, restored.planned.size)
        assertEquals("WEEKLY", restored.planned[0].periodicity)
    }
}
