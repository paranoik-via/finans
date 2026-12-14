package ru.rashody.app.ui.report

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.rashody.app.util.MoneyFormat
import ru.rashody.app.util.ReportBucket
import kotlin.math.roundToInt

private val FALLBACK_CATEGORY_COLOR = 0xFF546E7A.toInt()
private const val MAX_LABELS = 6

/**
 * Столбчатая диаграмма: по сумме или стопками по категориям.
 * [categoryColor] — цвет категории по её id. Тап по столбцу вызывает [onSelect].
 */
@Composable
fun ReportChart(
    buckets: List<ReportBucket>,
    categoryColor: Map<Long, Color>,
    stacked: Boolean,
    selectedIndex: Int?,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val barColor = MaterialTheme.colorScheme.primary
    val baselineColor = MaterialTheme.colorScheme.outlineVariant
    val selectionColor = MaterialTheme.colorScheme.onSurface
    val maxValue = buckets.maxOfOrNull { it.total } ?: 0L

    Column(modifier) {
        if (maxValue > 0) {
            Text(
                text = "Максимум: ${MoneyFormat.formatRub(maxValue)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(180.dp)
                .padding(top = 8.dp, bottom = 4.dp)
                .pointerInput(buckets) {
                    detectTapGestures { offset ->
                        if (buckets.isNotEmpty() && offset.y >= 0f && offset.y <= size.height.toFloat()) {
                            val slot = size.width.toFloat() / buckets.size
                            val index = (offset.x / slot).toInt().coerceIn(0, buckets.lastIndex)
                            onSelect(index)
                        }
                    }
                }
        ) {
            val width = size.width
            val height = size.height
            val baseline = height - 1f
            drawLine(baselineColor, Offset(0f, baseline), Offset(width, baseline), 2.dp.toPx())

            if (buckets.isEmpty() || maxValue <= 0) return@Canvas
            val slot = width / buckets.size
            val barWidth = minOf(slot * 0.7f, 28.dp.toPx())
            val radius = CornerRadius(minOf(barWidth / 4f, 6.dp.toPx()))

            buckets.forEachIndexed { index, bucket ->
                val left = slot * index + (slot - barWidth) / 2f
                val barHeight = height * bucket.total / maxValue
                if (bucket.total > 0) {
                    val barRect = RoundRect(left, baseline - barHeight, left + barWidth, baseline)
                    val barPath = Path().apply {
                        addRoundRect(
                            RoundRect(
                                left = left,
                                top = baseline - barHeight,
                                right = left + barWidth,
                                bottom = baseline,
                                topLeftCornerRadius = radius,
                                topRightCornerRadius = radius
                            )
                        )
                    }
                    if (stacked) {
                        clipPath(barPath) {
                            var bottom = baseline
                            bucket.byCategory.forEach { (categoryId, value) ->
                                val partHeight = height * value / maxValue
                                drawRect(
                                    color = categoryColor[categoryId] ?: Color(FALLBACK_CATEGORY_COLOR),
                                    topLeft = Offset(left, bottom - partHeight),
                                    size = Size(barWidth, partHeight)
                                )
                                bottom -= partHeight
                            }
                        }
                    } else {
                        drawRoundRect(
                            color = barColor,
                            topLeft = Offset(left, baseline - barHeight),
                            size = Size(barWidth, barHeight),
                            cornerRadius = radius
                        )
                    }
                } else {
                    // Пустой интервал — короткая отметка над осью.
                    val y = baseline - 2.dp.toPx()
                    drawLine(baselineColor, Offset(left, y), Offset(left + barWidth, y), 2.dp.toPx())
                }

                if (index == selectedIndex) {
                    drawRoundRect(
                        color = selectionColor,
                        topLeft = Offset(left - 2.dp.toPx(), 0f),
                        size = Size(barWidth + 4.dp.toPx(), height),
                        cornerRadius = radius,
                        style = Stroke(width = 1.5.dp.toPx())
                    )
                }
            }
        }

        // Подписи интервалов — не более MAX_LABELS, каждая по центру своего столбца.
        // Ширина подписи не зависит от ширины столбца, иначе при 31 столбце текст обрезается.
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val slot = maxWidth / buckets.size
            val labelWidth = if (buckets.size > MAX_LABELS) maxWidth / MAX_LABELS else slot
            buckets.forEachIndexed { index, bucket ->
                if (isLabeled(index, buckets.size)) {
                    val center = slot * index + slot / 2
                    val left = (center - labelWidth / 2).coerceIn(0.dp, maxWidth - labelWidth)
                    Box(
                        Modifier
                            .offset(x = left)
                            .width(labelWidth)
                    ) {
                        Text(
                            text = bucket.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }
}

private val labelIndices = HashMap<Int, Set<Int>>()

private fun isLabeled(index: Int, count: Int): Boolean {
    if (count <= MAX_LABELS) return true
    val step = (count - 1).toDouble() / (MAX_LABELS - 1)
    return labelIndices.getOrPut(count) {
        (0 until MAX_LABELS).map { (it * step).roundToInt() }.toSet()
    }.contains(index)
}
