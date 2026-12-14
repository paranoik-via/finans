package ru.rashody.app.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ru.rashody.app.util.MoneyFormat

/**
 * Карточка с суммой за месяц ([title] — подпись над суммой).
 * При заданном [budgetKopecks] под суммой полоса «потрачено из лимита»
 * с процентом; при достижении и превышении лимита краснеет.
 */
@Composable
fun MonthHeader(
    monthSpent: Long,
    modifier: Modifier = Modifier,
    title: String = "Расходы за месяц",
    budgetKopecks: Long = 0
) {
    Surface(
        color = MaterialTheme.colorScheme.primaryContainer,
        shape = MaterialTheme.shapes.large,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(20.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f)
            )
            Text(
                text = MoneyFormat.formatRub(monthSpent),
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
            if (budgetKopecks > 0) {
                val over = monthSpent >= budgetKopecks
                val fraction =
                    (monthSpent.toDouble() / budgetKopecks).coerceIn(0.0, 1.0).toFloat()
                Text(
                    text = "Потрачено ${MoneyFormat.formatRub(monthSpent)} " +
                        "из ${MoneyFormat.formatRub(budgetKopecks)}" +
                        " · ${monthSpent * 100 / budgetKopecks} %",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (over) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f)
                    },
                    modifier = Modifier.padding(top = 4.dp)
                )
                LinearProgressIndicator(
                    progress = { fraction },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                    color = if (over) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                    trackColor = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.15f)
                )
            }
        }
    }
}
