package ru.rashody.app.util

import ru.rashody.app.data.db.ExpenseWithCategory

/** Фильтр списка расходов: поиск по заметкам и выбор категории. */
object ExpenseFilter {

    /**
     * Оставляет записи, у которых заметка содержит [query] (без учёта
     * регистра; записи без заметки при поиске скрываются) и категория
     * совпадает с [categoryId] (null — любая). Пустой запрос без
     * выбранной категории возвращает список без изменений.
     */
    fun apply(
        items: List<ExpenseWithCategory>,
        query: String,
        categoryId: Long?
    ): List<ExpenseWithCategory> {
        if (query.isBlank() && categoryId == null) return items
        val needle = query.trim().lowercase()
        return items.filter { item ->
            (categoryId == null || item.expense.categoryId == categoryId) &&
                (needle.isEmpty() ||
                    item.expense.note?.lowercase()?.contains(needle) == true)
        }
    }
}
