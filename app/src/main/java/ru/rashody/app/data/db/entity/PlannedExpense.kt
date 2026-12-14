package ru.rashody.app.data.db.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import ru.rashody.app.util.Periodicity

/**
 * Запланированный расход. [amount] хранится в копейках (Long),
 * [date] — дата списания (начало дня, местное время, миллисекунды эпохи);
 * для периодичных списаний после каждого списания сдвигается на следующий период.
 * [personId] — необязательная отметка «кто тратит», переносится в созданный расход.
 *
 * Удаление используемой категории или человека запрещено на уровне БД (RESTRICT).
 */
@Entity(
    tableName = "planned_expenses",
    foreignKeys = [
        ForeignKey(
            entity = Category::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = Person::class,
            parentColumns = ["id"],
            childColumns = ["personId"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [Index("categoryId"), Index("personId")]
)
data class PlannedExpense(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val amount: Long,
    val categoryId: Long,
    val date: Long,
    val periodicity: Periodicity,
    val note: String? = null,
    val personId: Long? = null
)
