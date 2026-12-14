package ru.rashody.app.data.repo

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

/**
 * Хранит денежные настройки (в копейках) в DataStore: начальный баланс
 * (текущий остаток = начальный − сумма расходов) и месячный бюджет
 * (0 — лимит не задан).
 */
class BalanceRepository(private val context: Context) {

    private val startingBalanceKey = longPreferencesKey("starting_balance")
    private val monthlyBudgetKey = longPreferencesKey("monthly_budget")

    val startingBalance: Flow<Long> =
        context.dataStore.data.map { prefs -> prefs[startingBalanceKey] ?: 0L }

    suspend fun setStartingBalance(kopecks: Long) {
        context.dataStore.edit { prefs -> prefs[startingBalanceKey] = kopecks }
    }

    suspend fun getStartingBalance(): Long =
        context.dataStore.data.first()[startingBalanceKey] ?: 0L

    /** Лимит расходов на месяц; 0 — не задан (полоса на карточке месяца скрыта). */
    val monthlyBudget: Flow<Long> =
        context.dataStore.data.map { prefs -> prefs[monthlyBudgetKey] ?: 0L }

    suspend fun setMonthlyBudget(kopecks: Long) {
        context.dataStore.edit { prefs -> prefs[monthlyBudgetKey] = kopecks }
    }

    suspend fun getMonthlyBudget(): Long =
        context.dataStore.data.first()[monthlyBudgetKey] ?: 0L
}
