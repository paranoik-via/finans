package ru.rashody.app.util

import java.time.LocalDate

/**
 * Периодичность списания запланированного расхода.
 * Room хранит значение как имя константы (TEXT).
 */
enum class Periodicity(val label: String) {
    ONCE("Однократно"),
    DAILY("Каждый день"),
    WEEKLY("Каждую неделю"),
    MONTHLY("Каждый месяц"),
    YEARLY("Каждый год");

    /** Дата следующего списания после [date]. */
    fun nextDate(date: LocalDate): LocalDate = when (this) {
        ONCE -> throw IllegalStateException("Однократное списание не повторяется")
        DAILY -> date.plusDays(1)
        WEEKLY -> date.plusWeeks(1)
        MONTHLY -> date.plusMonths(1)
        YEARLY -> date.plusYears(1)
    }
}
