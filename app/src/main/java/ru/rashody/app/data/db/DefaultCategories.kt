package ru.rashody.app.data.db

/** Категория по умолчанию, создаваемая при первом запуске. */
data class DefaultCategory(
    val name: String,
    val color: Int,
    val emoji: String
)

/** Категории, предзаполняемые при создании базы. */
val DefaultCategories = listOf(
    DefaultCategory("Продукты", 0xFF2E7D32.toInt(), "🍎"),
    DefaultCategory("Транспорт", 0xFF1565C0.toInt(), "🚌"),
    DefaultCategory("Кафе и рестораны", 0xFFEF6C00.toInt(), "🍽"),
    DefaultCategory("Развлечения", 0xFF6A1B9A.toInt(), "🎬"),
    DefaultCategory("Здоровье", 0xFFC62828.toInt(), "💊"),
    DefaultCategory("Одежда", 0xFF00695C.toInt(), "👕"),
    DefaultCategory("Дом и быт", 0xFF6D4C41.toInt(), "🏠"),
    DefaultCategory("Связь", 0xFF0277BD.toInt(), "📱"),
    DefaultCategory("Подарки", 0xFFAD1457.toInt(), "🎁"),
    DefaultCategory("Другое", 0xFF546E7A.toInt(), "📦")
)

/** Палитра цветов для редактора категорий. */
val CategoryColorPresets: List<Int> = DefaultCategories.map { it.color }
