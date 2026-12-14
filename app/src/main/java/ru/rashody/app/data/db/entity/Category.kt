package ru.rashody.app.data.db.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Категория расхода. Название уникально, [color] — ARGB-цвет (Int),
 * [emoji] — короткий символ-эмодзи для отображения в списке.
 */
@Entity(tableName = "categories", indices = [Index(value = ["name"], unique = true)])
data class Category(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val color: Int,
    val emoji: String
)
