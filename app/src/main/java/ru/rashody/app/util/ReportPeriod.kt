package ru.rashody.app.util

import ru.rashody.app.data.db.ExpenseWithCategory
import ru.rashody.app.data.db.entity.Category
import ru.rashody.app.data.db.entity.Person
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

/** Период отчёта: месяц, год или произвольный диапазон (границы включительны). */
sealed interface ReportPeriod {
    val start: LocalDate
    /** Конец периода без обрезки по сегодняшнему дню. */
    val end: LocalDate

    data class Month(val month: YearMonth) : ReportPeriod {
        override val start: LocalDate get() = month.atDay(1)
        override val end: LocalDate get() = month.atEndOfMonth()
    }

    data class Year(val year: Int) : ReportPeriod {
        override val start: LocalDate get() = LocalDate.of(year, 1, 1)
        override val end: LocalDate get() = LocalDate.of(year, 12, 31)
    }

    data class Range(val from: LocalDate, val to: LocalDate) : ReportPeriod {
        override val start: LocalDate get() = minOf(from, to)
        override val end: LocalDate get() = maxOf(from, to)
    }
}

/** Шаг группировки графика. */
enum class ReportBucketSize { DAY, WEEK, MONTH }

/** Один столбец графика. */
data class ReportBucket(
    val start: LocalDate,
    val end: LocalDate,
    val label: String,
    val total: Long,
    val count: Int,
    /** categoryId → сумма в копейках. */
    val byCategory: Map<Long, Long>
)

/** Итог по категории за период. */
data class CategoryTotal(
    val category: Category?,
    val total: Long,
    val count: Int
)

/** Итог по человеку за период (person == null — расходы без отметки). */
data class PersonTotal(
    val person: Person?,
    val total: Long,
    val count: Int
)

/** Готовый отчёт по периоду. */
data class ReportResult(
    val total: Long,
    val count: Int,
    /** Число дней периода с учётом обрезки по сегодняшнему дню. */
    val days: Long,
    val buckets: List<ReportBucket>,
    val categories: List<CategoryTotal>,
    /** Записи периода в порядке списка расходов: свежие сверху. */
    val records: List<ExpenseWithCategory>
)

object ReportUtils {

    private val RU = Locale("ru")
    private val MONTH_TITLE: DateTimeFormatter = DateTimeFormatter.ofPattern("LLLL yyyy", RU)
    private val MONTH_SHORT: DateTimeFormatter = DateTimeFormatter.ofPattern("LLL", RU)
    private val DAY_MONTH: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM", RU)
    private val FULL_DATE: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM yyyy", RU)

    /** Название периода: «Декабрь 2026», «2026», «4 дек – 20 дек 2026». */
    fun title(period: ReportPeriod): String = when (period) {
        is ReportPeriod.Month -> period.month.atDay(1).format(MONTH_TITLE)
            .replaceFirstChar { it.titlecase(RU) }
        is ReportPeriod.Year -> period.year.toString()
        is ReportPeriod.Range -> {
            if (period.start.year == period.end.year) {
                "${period.start.format(DAY_MONTH)} – ${period.end.format(FULL_DATE)}"
            } else {
                "${period.start.format(FULL_DATE)} – ${period.end.format(FULL_DATE)}"
            }
        }
    }

    fun lengthDays(period: ReportPeriod): Long =
        ChronoUnit.DAYS.between(period.start, period.end) + 1

    /** Сдвигает период на один шаг назад (−1) или вперёд (1). */
    fun shift(period: ReportPeriod, direction: Int): ReportPeriod = when (period) {
        is ReportPeriod.Month -> ReportPeriod.Month(period.month.plusMonths(direction.toLong()))
        is ReportPeriod.Year -> ReportPeriod.Year(period.year + direction)
        is ReportPeriod.Range -> {
            val length = lengthDays(period)
            ReportPeriod.Range(
                period.start.plusDays(length * direction),
                period.end.plusDays(length * direction)
            )
        }
    }

    /** Можно ли сдвинуться вперёд, не выйдя в будущее. */
    fun canGoForward(period: ReportPeriod, today: LocalDate): Boolean = when (period) {
        is ReportPeriod.Month -> period.month < YearMonth.from(today)
        is ReportPeriod.Year -> period.year < today.year
        is ReportPeriod.Range -> false
    }

    /** Месяц и год обрезаются по сегодняшнему дню. */
    fun endOf(period: ReportPeriod, today: LocalDate): LocalDate = when (period) {
        is ReportPeriod.Month, is ReportPeriod.Year -> minOf(period.end, today)
        is ReportPeriod.Range -> period.end
    }

    fun bucketSize(period: ReportPeriod): ReportBucketSize = when (period) {
        is ReportPeriod.Month -> ReportBucketSize.DAY
        is ReportPeriod.Year -> ReportBucketSize.MONTH
        is ReportPeriod.Range -> when (val length = lengthDays(period)) {
            in 0..31 -> ReportBucketSize.DAY
            in 32..92 -> ReportBucketSize.WEEK
            else -> {
                if (length > 0) ReportBucketSize.MONTH else ReportBucketSize.DAY
            }
        }
    }

    /** Считает отчёт: итоги, столбцы графика и разбивку по категориям. */
    fun build(
        period: ReportPeriod,
        items: List<ExpenseWithCategory>,
        today: LocalDate,
        zone: ZoneId = ZoneId.systemDefault()
    ): ReportResult {
        val start = period.start
        // Будущие дни не отбрасываем: расход с будущей датой всё равно расход.
        val end = period.end
        val size = bucketSize(period)

        // Границы столбцов: начало, конец (включительно), подпись.
        val spans: List<Triple<LocalDate, LocalDate, String>> = when (size) {
            ReportBucketSize.DAY ->
                generateSequence(start) { it.plusDays(1) }
                    .takeWhile { !it.isAfter(end) }
                    .map { Triple(it, it, dayLabel(period, it)) }
                    .toList()
            ReportBucketSize.WEEK ->
                generateSequence(start) { it.plusDays(7) }
                    .takeWhile { !it.isAfter(end) }
                    .map { Triple(it, minOf(it.plusDays(6), end), it.format(DAY_MONTH)) }
                    .toList()
            ReportBucketSize.MONTH ->
                generateSequence(YearMonth.from(start)) { it.plusMonths(1) }
                    .takeWhile { !it.isAfter(YearMonth.from(end)) }
                    .map { month ->
                        Triple(
                            maxOf(month.atDay(1), start),
                            minOf(month.atEndOfMonth(), end),
                            month.atDay(1).format(MONTH_SHORT)
                        )
                    }
                    .toList()
        }

        val n = spans.size
        val totals = LongArray(n)
        val counts = IntArray(n)
        val byCategory = Array(n) { LinkedHashMap<Long, Long>() }
        val categoryTotals = LinkedHashMap<Long, Long>()
        val categoryCounts = HashMap<Long, Int>()
        val categoryById = HashMap<Long, Category>()
        val records = ArrayList<ExpenseWithCategory>()
        var total = 0L

        for (item in items) {
            val expense = item.expense
            val date = DateUtils.toLocalDate(expense.date, zone)
            if (date.isBefore(start) || date.isAfter(end)) continue
            val index = when (size) {
                ReportBucketSize.DAY -> ChronoUnit.DAYS.between(start, date).toInt()
                ReportBucketSize.WEEK -> (ChronoUnit.DAYS.between(start, date) / 7).toInt()
                ReportBucketSize.MONTH ->
                    ChronoUnit.MONTHS.between(YearMonth.from(start), YearMonth.from(date)).toInt()
            }
            if (index !in 0 until n) continue

            records.add(item)
            totals[index] += expense.amount
            counts[index]++
            byCategory[index][expense.categoryId] =
                (byCategory[index][expense.categoryId] ?: 0L) + expense.amount
            categoryTotals[expense.categoryId] =
                (categoryTotals[expense.categoryId] ?: 0L) + expense.amount
            categoryCounts[expense.categoryId] = (categoryCounts[expense.categoryId] ?: 0) + 1
            item.category?.let { categoryById[it.id] = it }
            total += expense.amount
        }

        val buckets = spans.mapIndexed { i, (from, to, label) ->
            ReportBucket(from, to, label, totals[i], counts[i], byCategory[i])
        }
        val categories = categoryTotals.entries
            .sortedByDescending { it.value }
            .map { (categoryId, sum) ->
                CategoryTotal(categoryById[categoryId], sum, categoryCounts[categoryId] ?: 0)
            }
        // Среднее считаем по прошедшим дням периода, чтобы текущий месяц не занижался.
        val lastElapsed = endOf(period, today)
        val days = if (lastElapsed.isBefore(start)) 0L else ChronoUnit.DAYS.between(start, lastElapsed) + 1

        return ReportResult(total, counts.sum(), days, buckets, categories, records)
    }

    /** «4» внутри одного месяца, иначе «4 дек». */
    private fun dayLabel(period: ReportPeriod, date: LocalDate): String =
        if (YearMonth.from(period.start) == YearMonth.from(period.end)) {
            date.dayOfMonth.toString()
        } else {
            date.format(DAY_MONTH)
        }

    /**
     * Группирует записи периода по человеку «кто тратит», по убыванию суммы.
     * Расходы без отметки собираются в итог с person == null («Без отметки»).
     */
    fun groupByPerson(records: List<ExpenseWithCategory>): List<PersonTotal> {
        val totals = LinkedHashMap<Long, Long>()
        val counts = HashMap<Long, Int>()
        val personById = HashMap<Long, Person>()
        records.forEach { item ->
            val id = item.expense.personId ?: NO_PERSON
            totals[id] = (totals[id] ?: 0L) + item.expense.amount
            counts[id] = (counts[id] ?: 0) + 1
            item.person?.let { personById[it.id] = it }
        }
        return totals.entries
            .sortedByDescending { it.value }
            .map { (id, sum) -> PersonTotal(personById[id], sum, counts[id] ?: 0) }
    }

    /** Ключ расходов без отметки человека в группировках. */
    private const val NO_PERSON = -1L
}
