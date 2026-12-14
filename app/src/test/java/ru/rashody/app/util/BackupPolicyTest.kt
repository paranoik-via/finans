package ru.rashody.app.util

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupPolicyTest {

    private val NOW = 1_700_000_000_000L
    private val DAY = 24L * 60 * 60 * 1000

    // --- Автокопия раз в неделю ---

    @Test
    fun autoDue_whenNeverBackedUp() {
        assertTrue(BackupPolicy.isAutoDue(0, NOW))
    }

    @Test
    fun autoDue_exactlyAfterWeek() {
        assertTrue(BackupPolicy.isAutoDue(NOW - BackupPolicy.AUTO_INTERVAL_MS, NOW))
    }

    @Test
    fun autoNotDue_sixDays() {
        assertFalse(BackupPolicy.isAutoDue(NOW - 6 * DAY, NOW))
    }

    @Test
    fun autoNotDue_yesterday() {
        assertFalse(BackupPolicy.isAutoDue(NOW - DAY, NOW))
    }

    // --- Напоминание «копии не было месяц» ---

    @Test
    fun reminder_notWhenNoDataAndNoBackup() {
        assertFalse(BackupPolicy.isReminderDue(0, 0, 0, NOW))
    }

    @Test
    fun reminder_whenNeverBackedUpButDataIsOld() {
        assertTrue(BackupPolicy.isReminderDue(0, NOW - 40 * DAY, 0, NOW))
    }

    @Test
    fun reminder_notWhenDataIsYoung() {
        // Копий не было, но и расходы появились меньше месяца назад — не дёргаем.
        assertFalse(BackupPolicy.isReminderDue(0, NOW - 10 * DAY, 0, NOW))
    }

    @Test
    fun reminder_whenBackupIsOld() {
        assertTrue(BackupPolicy.isReminderDue(NOW - 30 * DAY, NOW - 100 * DAY, 0, NOW))
    }

    @Test
    fun reminder_notWhenBackupIsFresh() {
        // Свежая копия прячет напоминание даже при старых данных.
        assertFalse(BackupPolicy.isReminderDue(NOW - DAY, NOW - 100 * DAY, 0, NOW))
    }

    @Test
    fun reminder_notWhenSnoozed() {
        assertFalse(BackupPolicy.isReminderDue(NOW - 30 * DAY, 0, NOW + DAY, NOW))
    }

    @Test
    fun reminder_whenSnoozeExpired() {
        assertTrue(BackupPolicy.isReminderDue(NOW - 30 * DAY, 0, NOW - DAY, NOW))
    }
}
