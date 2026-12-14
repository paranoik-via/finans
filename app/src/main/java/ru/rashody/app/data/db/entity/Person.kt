package ru.rashody.app.data.db.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Человек — вторая ось учёта расходов наряду с категорией
 * («Обучение» + «Сын»). Название уникально, [emoji] — короткий
 * символ-эмодзи для отображения в списках и чипах.
 *
 * Удаление используемого человека запрещено на уровне БД (RESTRICT
 * в expenses и planned_expenses).
 */
@Entity(tableName = "persons", indices = [Index(value = ["name"], unique = true)])
data class Person(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val emoji: String
)
