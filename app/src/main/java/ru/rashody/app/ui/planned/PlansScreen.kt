package ru.rashody.app.ui.planned

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import ru.rashody.app.data.db.PlannedWithCategory
import ru.rashody.app.ui.components.MonthHeader
import ru.rashody.app.util.DateUtils
import ru.rashody.app.util.MoneyFormat

private val FALLBACK_CATEGORY_COLOR = 0xFF546E7A.toInt()

/** Планы: сумма списаний за месяц, список планов и кнопка «+» внизу. */
@Composable
fun PlansScreen(
    onMenu: () -> Unit,
    viewModel: PlansViewModel = viewModel(factory = PlansViewModel.Factory)
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val sheetState by viewModel.sheetState.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val persons by viewModel.persons.collectAsStateWithLifecycle()

    Scaffold(
        floatingActionButton = {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                FloatingActionButton(
                    onClick = viewModel::openAddSheet,
                    shape = CircleShape,
                    modifier = Modifier.size(72.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = "Добавить запланированный расход",
                        modifier = Modifier.size(32.dp)
                    )
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            IconButton(onClick = onMenu) {
                Icon(Icons.Filled.Menu, contentDescription = "Меню")
            }
            MonthHeader(
                monthSpent = uiState.monthPlanned,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
                title = "Запланировано в этом месяце"
            )
            if (uiState.items.isEmpty()) {
                EmptyState()
            } else {
                // Отступ снизу, чтобы кнопка «+» не закрывала последние планы.
                PlannedList(
                    items = uiState.items,
                    contentPadding = PaddingValues(bottom = 96.dp),
                    onClick = viewModel::openEditSheet
                )
            }
        }
    }

    when (val state = sheetState) {
        is PlannedSheetState.Open -> PlannedSheet(
            state = state,
            categories = categories,
            persons = persons,
            onSave = viewModel::savePlanned,
            onDelete = viewModel::deletePlanned,
            onDismiss = viewModel::closeSheet
        )
        PlannedSheetState.Closed -> Unit
    }
}

@Composable
private fun PlannedList(
    items: List<PlannedWithCategory>,
    contentPadding: PaddingValues,
    onClick: (PlannedWithCategory) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        items(items, key = { it.planned.id }) { item ->
            PlannedRow(item, onClick)
        }
    }
}

@Composable
private fun PlannedRow(item: PlannedWithCategory, onClick: (PlannedWithCategory) -> Unit) {
    val category = item.category
    val name = category?.name ?: "Без категории"
    val emoji = category?.emoji ?: "📦"
    val color = category?.color ?: FALLBACK_CATEGORY_COLOR
    // «Каждый месяц · Сын · комментарий» — из того, что задано.
    val subtitle = listOfNotNull(
        item.planned.periodicity.label,
        item.person?.let { "${it.emoji} ${it.name}" },
        item.planned.note
    ).joinToString(" · ")

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick(item) }
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(Color(color)),
            contentAlignment = Alignment.Center
        ) {
            Text(text = emoji, fontSize = 20.sp)
        }
        Spacer(Modifier.size(12.dp))
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = name,
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Column(
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = DateUtils.formatPlannedDate(DateUtils.toLocalDate(item.planned.date)),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "-${MoneyFormat.formatRub(item.planned.amount)}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun EmptyState() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = Icons.Filled.DateRange,
            contentDescription = null,
            modifier = Modifier.size(64.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
        )
        Spacer(Modifier.size(16.dp))
        Text(
            text = "Пока нет запланированных расходов",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.size(8.dp))
        Text(
            text = "Нажмите «+»,\nчтобы запланировать расход",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}
