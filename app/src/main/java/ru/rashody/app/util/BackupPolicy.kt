package ru.rashody.app.util

/** Правила автобэкапа и напоминаний о нём. */
object BackupPolicy {

    /** Автокопия делается, если прошлой было больше недели (или её не было). */
    const val AUTO_INTERVAL_MS: Long = 7L * 24 * 60 * 60 * 1000

    /** Напоминание на главной, если копии не было месяц. */
    const val REMINDER_INTERVAL_MS: Long = 30L * 24 * 60 * 60 * 1000

    /** Пора ли при запуске приложения сохранить недельную автокопию. */
    fun isAutoDue(lastBackupAt: Long, now: Long): Boolean =
        lastBackupAt <= 0 || now - lastBackupAt >= AUTO_INTERVAL_MS

    /**
     * Показать ли напоминание на главной. Считаем месяц от того, что было
     * позже — последней копии ([lastBackupAt]) или самого раннего расхода
     * ([firstExpenseAt]): пока база молодая, напоминание не дёргает,
     * а свежая копия прячет его даже при старых данных.
     */
    fun isReminderDue(
        lastBackupAt: Long,
        firstExpenseAt: Long,
        snoozeUntil: Long,
        now: Long
    ): Boolean {
        val anchor = maxOf(lastBackupAt, firstExpenseAt)
        if (anchor <= 0) return false
        return now - anchor >= REMINDER_INTERVAL_MS && now >= snoozeUntil
    }
}
