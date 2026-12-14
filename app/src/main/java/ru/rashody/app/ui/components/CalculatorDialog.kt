package ru.rashody.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.rashody.app.util.Calc
import ru.rashody.app.util.MoneyFormat

/** Символы-операторы на клавиатуре калькулятора. */
private val OPERATORS = listOf("+", "−", "×", "÷")

/** Строки клавиатуры: цифры, операторы, C и ⌫. */
private val KEYPAD_ROWS = listOf(
    listOf("C", "⌫", "÷", "×"),
    listOf("7", "8", "9", "−"),
    listOf("4", "5", "6", "+"),
    listOf("1", "2", "3", "=")
)

/** Ограничение длины выражения — от бессмысленно длинного ввода. */
private const val MAX_LENGTH = 40

/**
 * Калькулятор для поля суммы: открывается из листа расхода или плана,
 * показывает выражение и живой результат, «Готово» возвращает сумму
 * в копейках обратно в поле.
 */
@Composable
fun CalculatorDialog(
    initialExpression: String,
    onResult: (kopecks: Long) -> Unit,
    onDismiss: () -> Unit
) {
    var expression by remember { mutableStateOf(initialExpression) }
    val result = Calc.evalToKopecks(expression)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Калькулятор") },
        text = {
            Column {
                Text(
                    text = expression.ifEmpty { "0" },
                    style = MaterialTheme.typography.headlineSmall,
                    textAlign = TextAlign.End,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = result?.let { "= ${MoneyFormat.formatRub(it)}" } ?: "",
                    style = MaterialTheme.typography.titleMedium,
                    color = if (result != null && result <= 0) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.secondary
                    },
                    textAlign = TextAlign.End,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    KEYPAD_ROWS.forEach { rowKeys ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            rowKeys.forEach { key ->
                                CalcKey(
                                    label = key,
                                    modifier = Modifier.weight(1f),
                                    onClick = { expression = press(expression, key) }
                                )
                            }
                        }
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        CalcKey(
                            label = "0",
                            modifier = Modifier.weight(2f),
                            onClick = { expression = press(expression, "0") }
                        )
                        CalcKey(
                            label = ",",
                            modifier = Modifier.weight(2f),
                            onClick = { expression = press(expression, ",") }
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { result?.let(onResult) },
                enabled = result != null && result > 0
            ) { Text("Готово") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Отмена") }
        }
    )
}

/** Крупная клавиша клавиатуры. */
@Composable
private fun CalcKey(label: String, modifier: Modifier, onClick: () -> Unit) {
    FilledTonalButton(
        onClick = onClick,
        modifier = modifier.height(52.dp),
        contentPadding = PaddingValues(0.dp)
    ) {
        Text(label, fontSize = 20.sp)
    }
}

/** Применяет нажатие клавиши к выражению. */
private fun press(expression: String, key: String): String {
    val last = expression.lastOrNull()
    val lastIsOperator = last != null && last.toString() in OPERATORS
    return when (key) {
        "C" -> ""
        "⌫" -> expression.dropLast(1)
        "=" -> {
            val result = Calc.evalToKopecks(expression)
            if (result == null || result <= 0) expression
            else MoneyFormat.formatPlain(result)
        }
        in OPERATORS -> when {
            expression.isEmpty() && key == "−" -> "−"
            expression.isEmpty() -> expression
            lastIsOperator -> expression.dropLast(1) + key
            else -> expression + key
        }
        "," -> when {
            expression.isEmpty() -> "0,"
            lastIsOperator -> expression + "0,"
            else -> {
                val tail = expression.takeLastWhile { it.isDigit() || it == ',' || it == '.' }
                if (tail.contains(',') || tail.contains('.')) expression else expression + ","
            }
        }
        else -> if (expression.length >= MAX_LENGTH) expression else expression + key
    }
}
