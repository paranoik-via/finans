package ru.rashody.app.ui.report

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.material3.rememberTooltipState
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import ru.rashody.app.data.db.ExpenseWithCategory
import ru.rashody.app.ui.expense.ExpenseSheet
import ru.rashody.app.ui.expense.ExpenseSheetState
import ru.rashody.app.util.CategoryTotal
import ru.rashody.app.util.DateUtils
import ru.rashody.app.util.MoneyFormat
import ru.rashody.app.util.PersonTotal
import ru.rashody.app.util.ReportPeriod
import ru.rashody.app.util.operationsPlural
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val FALLBACK_CATEGORY_COLOR = 0xFF546E7A.toInt()
private val RANGE_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM", Locale("ru"))
private val RANGE_FORMAT_WITH_YEAR: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM yyyy", Locale("ru"))

/** Отчёт: расходы за месяц, год или произвольный период с графиком. */
@Composable
fun ReportScreen(
    onMenu: () -> Unit,
    viewModel: ReportViewModel = viewModel(factory = ReportViewModel.Factory)
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val sheetState by viewModel.sheetState.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val persons by viewModel.persons.collectAsStateWithLifecycle()
    var showRangePicker by remember { mutableStateOf(false) }
    var selectedBucket by remember(state.period) { mutableStateOf<Int?>(null) }
    // Раскрытая в списке категория или человек; сбрасывается при смене
    // периода и переключении между «по категориям» и «по людям».
    var expandedKey by rememberSaveable(state.period, state.byPerson) { mutableStateOf<Long?>(null) }

    val categoryColor = remember(state.categories) {
        state.categories.associate { (it.category?.id ?: -1L) to Color(it.category?.color ?: FALLBACK_CATEGORY_COLOR) }
    }

    Scaffold { scaffoldPadding ->
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(scaffoldPadding),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            // Сдвиг влево ставит бургер вровень с остальными экранами.
            IconButton(onClick = onMenu, modifier = Modifier.offset(x = (-16).dp)) {
                Icon(Icons.Filled.Menu, contentDescription = "Меню")
            }
        }
        item {
            Text(
                text = "Отчёт",
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.padding(top = 8.dp)
            )
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ReportMode.entries.forEach { mode ->
                    FilterChip(
                        selected = isMode(state.period, mode),
                        onClick = { viewModel.setMode(mode) },
                        label = { Text(modeTitle(mode)) }
                    )
                }
            }
        }
        item {
            PeriodNavigator(
                state = state,
                onBack = { viewModel.shift(-1) },
                onForward = { viewModel.shift(1) },
                onPickRange = { showRangePicker = true }
            )
        }

        if (state.count == 0) {
            item { EmptyReport() }
        } else {
            item { SummaryCard(state) }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BreakdownChip(
                        emoji = "💰",
                        title = "По сумме",
                        selected = !state.stacked && !state.byPerson,
                        onClick = {
                            viewModel.setStacked(false)
                            viewModel.setByPerson(false)
                        }
                    )
                    BreakdownChip(
                        emoji = "🏷",
                        title = "По категориям",
                        selected = state.stacked,
                        onClick = {
                            viewModel.setStacked(true)
                            viewModel.setByPerson(false)
                        }
                    )
                    BreakdownChip(
                        emoji = "👥",
                        title = "По людям",
                        selected = state.byPerson,
                        onClick = { viewModel.setByPerson(true) }
                    )
                }
            }
            item {
                val index = selectedBucket
                val bucket = index?.let { state.buckets.getOrNull(it) }
                Column {
                    ReportChart(
                        buckets = state.buckets,
                        categoryColor = categoryColor,
                        stacked = state.stacked,
                        selectedIndex = index,
                        onSelect = { clicked -> selectedBucket = if (index == clicked) null else clicked }
                    )
                    if (bucket != null) {
                        Text(
                            text = bucketTitle(bucket) + ": ${MoneyFormat.formatRub(bucket.total)}" +
                                ", ${operationsPlural(bucket.count)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }
            }
            item {
                Text(
                    text = if (state.byPerson) "Люди" else "Категории",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
            if (state.byPerson) {
                state.persons.forEach { person ->
                    val key = person.rowKey()
                    val expanded = expandedKey == key
                    item(key = "person-$key") {
                        Column {
                            PersonTotalRow(
                                item = person,
                                periodTotal = state.total,
                                expanded = expanded,
                                onClick = { expandedKey = if (expanded) null else key }
                            )
                            if (expanded) {
                                CategoryRecords(
                                    records = person.recordsFrom(state.records),
                                    period = state.period,
                                    showPerson = false,
                                    onClick = viewModel::openEditSheet
                                )
                            }
                        }
                    }
                }
            } else {
                state.categories.forEach { category ->
                    val key = category.rowKey()
                    val expanded = expandedKey == key
                    item(key = key) {
                        Column {
                            CategoryRow(
                                item = category,
                                periodTotal = state.total,
                                expanded = expanded,
                                onClick = { expandedKey = if (expanded) null else key }
                            )
                            if (expanded) {
                                CategoryRecords(
                                    records = category.recordsFrom(state.records),
                                    period = state.period,
                                    showPerson = true,
                                    onClick = viewModel::openEditSheet
                                )
                            }
                        }
                    }
                }
            }
        }
    }
    }

    when (val sheet = sheetState) {
        is ExpenseSheetState.Open -> ExpenseSheet(
            state = sheet,
            categories = categories,
            persons = persons,
            onSave = viewModel::saveExpense,
            onDelete = viewModel::deleteExpense,
            onDismiss = viewModel::closeSheet
        )
        ExpenseSheetState.Closed -> Unit
    }

    if (showRangePicker) {
        RangePickerDialog(
            current = state.period as? ReportPeriod.Range,
            onConfirm = { from, to ->
                viewModel.setRange(from, to)
                showRangePicker = false
            },
            onDismiss = { showRangePicker = false }
        )
    }
}

private fun isMode(period: ReportPeriod, mode: ReportMode): Boolean = when (mode) {
    ReportMode.MONTH -> period is ReportPeriod.Month
    ReportMode.YEAR -> period is ReportPeriod.Year
    ReportMode.RANGE -> period is ReportPeriod.Range
}

private fun modeTitle(mode: ReportMode): String = when (mode) {
    ReportMode.MONTH -> "Месяц"
    ReportMode.YEAR -> "Год"
    ReportMode.RANGE -> "Период"
}

/**
 * Чип режима разбивки отчёта: только эмодзи — три чипа помещаются на узком
 * экране. Подпись показывается при наведении (мышь) или долгом тапе
 * (Material-тултип), для доступности продублирована в contentDescription.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BreakdownChip(
    emoji: String,
    title: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    TooltipBox(
        positionProvider = TooltipDefaults.rememberPlainTooltipPositionProvider(),
        tooltip = { PlainTooltip { Text(title) } },
        state = rememberTooltipState()
    ) {
        FilterChip(
            selected = selected,
            onClick = onClick,
            label = { Text(emoji, fontSize = 18.sp) },
            modifier = Modifier.semantics { contentDescription = title }
        )
    }
}

private fun bucketTitle(bucket: ru.rashody.app.util.ReportBucket): String =
    if (bucket.start == bucket.end) {
        DateUtils.formatDayHeader(bucket.start)
    } else if (bucket.start.year == bucket.end.year) {
        "${bucket.start.format(RANGE_FORMAT)} – ${bucket.end.format(RANGE_FORMAT_WITH_YEAR)}"
    } else {
        "${bucket.start.format(RANGE_FORMAT_WITH_YEAR)} – ${bucket.end.format(RANGE_FORMAT_WITH_YEAR)}"
    }

/** Ключ строки категории: id категории или −1 у расходов без категории. */
private fun CategoryTotal.rowKey(): Long = category?.id ?: -1L

/** Записи периода, относящиеся к строке категории. */
private fun CategoryTotal.recordsFrom(records: List<ExpenseWithCategory>): List<ExpenseWithCategory> =
    records.filter { it.category?.id == category?.id }

/** Ключ строки человека: id человека или −1 у расходов без отметки. */
private fun PersonTotal.rowKey(): Long = person?.id ?: -1L

/** Записи периода, относящиеся к строке человека. */
private fun PersonTotal.recordsFrom(records: List<ExpenseWithCategory>): List<ExpenseWithCategory> =
    records.filter { (it.expense.personId ?: -1L) == rowKey() }

/** «5 декабря», если период в пределах одного года, иначе «5 декабря 2026». */
private fun recordDate(date: LocalDate, period: ReportPeriod): String =
    if (period.start.year == period.end.year) date.format(RANGE_FORMAT) else date.format(RANGE_FORMAT_WITH_YEAR)

@Composable
private fun PeriodNavigator(
    state: ReportUiState,
    onBack: () -> Unit,
    onForward: () -> Unit,
    onPickRange: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.Filled.ArrowBack, contentDescription = "Предыдущий период")
        }
        Text(
            text = state.title,
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f)
        )
        if (state.period is ReportPeriod.Range) {
            TextButton(onClick = onPickRange) { Text("Выбрать") }
        } else {
            IconButton(onClick = onForward, enabled = state.canGoForward) {
                Icon(Icons.Filled.ArrowForward, contentDescription = "Следующий период")
            }
        }
    }
}

@Composable
private fun SummaryCard(state: ReportUiState) {
    Surface(
        color = MaterialTheme.colorScheme.primaryContainer,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(20.dp)) {
            Text(
                text = "Расходы за период",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f)
            )
            Text(
                text = MoneyFormat.formatRub(state.total),
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
            Spacer(Modifier.size(8.dp))
            Text(
                text = buildString {
                    append(operationsPlural(state.count))
                    if (state.avgPerDay > 0) {
                        append(" · в среднем ${MoneyFormat.formatRub(state.avgPerDay)} в день")
                    }
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
            val delta = state.deltaPercent
            if (delta != null) {
                Text(
                    text = "${formatDelta(delta)} к предыдущему периоду",
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (delta > 0) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    },
                    modifier = Modifier.padding(top = 4.dp)
                )
            } else if (state.hasPrevious.not() && state.total > 0) {
                Text(
                    text = "За предыдущий период расходов не было",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f),
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }
    }
}

/** Строка категории: тап раскрывает под ней записи этой категории за период. */
@Composable
private fun CategoryRow(
    item: CategoryTotal,
    periodTotal: Long,
    expanded: Boolean,
    onClick: () -> Unit
) {
    val name = item.category?.name ?: "Без категории"
    val emoji = item.category?.emoji ?: "📦"
    val color = Color(item.category?.color ?: FALLBACK_CATEGORY_COLOR)
    val share = if (periodTotal > 0) (item.total * 100.0 / periodTotal).toInt() else 0

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(color),
            contentAlignment = Alignment.Center
        ) {
            Text(text = emoji, fontSize = 18.sp)
        }
        Spacer(Modifier.size(12.dp))
        Column(Modifier.weight(1f)) {
            Text(text = name, style = MaterialTheme.typography.titleMedium)
            Text(
                text = "${share}% · ${operationsPlural(item.count)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            text = MoneyFormat.formatRub(item.total),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.error
        )
        Icon(
            imageVector = if (expanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
            contentDescription = if (expanded) "Свернуть записи" else "Показать записи",
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/** Строка человека: тап раскрывает под ней его записи за период. */
@Composable
private fun PersonTotalRow(
    item: PersonTotal,
    periodTotal: Long,
    expanded: Boolean,
    onClick: () -> Unit
) {
    val name = item.person?.name ?: "Без отметки"
    val emoji = item.person?.emoji ?: "👤"
    val share = if (periodTotal > 0) (item.total * 100.0 / periodTotal).toInt() else 0

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            Text(text = emoji, fontSize = 18.sp)
        }
        Spacer(Modifier.size(12.dp))
        Column(Modifier.weight(1f)) {
            Text(text = name, style = MaterialTheme.typography.titleMedium)
            Text(
                text = "${share}% · ${operationsPlural(item.count)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            text = MoneyFormat.formatRub(item.total),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.error
        )
        Icon(
            imageVector = if (expanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
            contentDescription = if (expanded) "Свернуть записи" else "Показать записи",
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/** Записи раскрытой категории: список под её строкой и линия от кружка категории. */
@Composable
private fun CategoryRecords(
    records: List<ExpenseWithCategory>,
    period: ReportPeriod,
    showPerson: Boolean,
    onClick: (ExpenseWithCategory) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 17.dp, bottom = 8.dp)
            .height(IntrinsicSize.Min)
    ) {
        Box(
            modifier = Modifier
                .width(2.dp)
                .fillMaxHeight()
                .background(MaterialTheme.colorScheme.outlineVariant, CircleShape)
        )
        Column(modifier = Modifier.padding(start = 14.dp)) {
            records.forEach { item ->
                ReportRecordRow(
                    item = item,
                    dateText = recordDate(DateUtils.toLocalDate(item.expense.date), period),
                    showPerson = showPerson,
                    onClick = { onClick(item) }
                )
            }
        }
    }
}

/** Запись периода: дата, заметка и сумма; тап открывает лист редактирования. */
@Composable
private fun ReportRecordRow(
    item: ExpenseWithCategory,
    dateText: String,
    showPerson: Boolean,
    onClick: () -> Unit
) {
    val category = item.category
    val emoji = category?.emoji ?: "📦"
    val color = category?.color ?: FALLBACK_CATEGORY_COLOR
    // Подпись: «кто тратит» и заметка через точку — то, что есть.
    // В списке по людям человек уже известен из заголовка — не повторяем.
    val subtitle = listOfNotNull(
        if (showPerson) item.person?.let { "${it.emoji} ${it.name}" } else null,
        item.expense.note
    ).joinToString(" · ")

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .heightIn(min = 48.dp)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(Color(color)),
            contentAlignment = Alignment.Center
        ) {
            Text(text = emoji, fontSize = 16.sp)
        }
        Spacer(Modifier.size(12.dp))
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = dateText,
                style = MaterialTheme.typography.bodyLarge
            )
            if (subtitle.isNotEmpty()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Text(
            text = "-${MoneyFormat.formatRub(item.expense.amount)}",
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.error
        )
    }
}

@Composable
private fun EmptyReport() {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = "Нет расходов за этот период",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(32.dp)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RangePickerDialog(
    current: ReportPeriod.Range?,
    onConfirm: (java.time.LocalDate, java.time.LocalDate) -> Unit,
    onDismiss: () -> Unit
) {
    val zone = remember { ZoneId.systemDefault() }
    val today = remember { java.time.LocalDate.now(zone) }
    val range = current ?: ReportPeriod.Range(today.minusDays(29), today)
    val pickerState = rememberDateRangePickerState(
        initialSelectedStartDateMillis = DateUtils.toDatePickerMillis(
            range.start.atStartOfDay(zone).toInstant().toEpochMilli(), zone
        ),
        initialSelectedEndDateMillis = DateUtils.toDatePickerMillis(
            range.end.atStartOfDay(zone).toInstant().toEpochMilli(), zone
        )
    )

    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            val start = pickerState.selectedStartDateMillis
            val end = pickerState.selectedEndDateMillis
            TextButton(
                onClick = {
                    if (start != null && end != null) {
                        onConfirm(DateUtils.datePickerToLocalDate(start, zone), DateUtils.datePickerToLocalDate(end, zone))
                    }
                },
                enabled = start != null && end != null
            ) { Text("ОК") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Отмена") }
        }
    ) {
        // Без ограничения по высоте два календарных месяца не помещаются
        // в диалог, и кнопки «ОК»/«Отмена» уходят за край экрана.
        // С ограничением месяцы прокручиваются внутри календаря.
        DateRangePicker(
            state = pickerState,
            showModeToggle = false,
            modifier = Modifier.heightIn(max = 430.dp)
        )
    }
}
