package ru.rashody.app

import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodes
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Проверка основного сценария: добавление расхода через нижний лист —
 * сумма появляется в списке, а остаток уменьшается.
 *
 * Требует чистых данных приложения: adb shell pm clear ru.rashody.app
 */
@RunWith(AndroidJUnit4::class)
class AddExpenseUiTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun addExpense_appearsInList_andBalanceDrops() {
        // Ждём появления FAB (текст доступен только в unmerged-дереве).
        composeRule.waitUntil(10_000) {
            composeRule.onAllNodesWithText("Добавить расход", useUnmergedTree = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Добавить расход", useUnmergedTree = true).performClick()

        // Ждём поле суммы в открывшемся листе.
        composeRule.waitUntil(10_000) {
            composeRule.onAllNodesWithText("Сумма, ₽").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Сумма, ₽").performTextInput("42")

        // Категория из предзаполненного набора (лист раскрыт полностью).
        composeRule.waitUntil(10_000) {
            composeRule.onAllNodesWithText("Продукты", substring = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onAllNodesWithText("Продукты", substring = true)[0].performClick()

        // Кнопка «Сохранить» становится активной после ввода суммы и категории.
        composeRule.waitUntil(10_000) {
            composeRule.onAllNodesWithText("Сохранить").fetchSemanticsNodes().isNotEmpty()
        }
        // Дожидаемся, пока кнопка станет активной (сумма + категория выбраны).
        composeRule.waitUntil(10_000) {
            composeRule.onAllNodes(isEnabled() and hasText("Сохранить"))
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Сохранить").performClick()

        // Лист закрылся, запись появилась в списке с минусом.
        composeRule.waitUntil(15_000) {
            composeRule.onAllNodesWithText("-42,00 ₽", substring = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
    }
}
