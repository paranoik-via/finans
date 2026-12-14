package ru.rashody.app.data.db.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Расход. [amount] хранится в копейках (Long), чтобы избежать ошибок
 * чисел с плавающей точкой. [date] — миллисекунды эпохи (местное время).
 * [personId] — необязательная отметка «кто тратит».
 *
 * Удаление используемой категории или человека запрещено на уровне БД (RESTRICT).
 */
@Entity(
    tableName = "expenses",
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
data class Expense(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val amount: Long,
    val categoryId: Long,
    val date: Long,
    val note: String? = null,
    val personId: Long? = null
)
