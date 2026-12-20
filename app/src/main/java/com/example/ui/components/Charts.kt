package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.DailyRecordSnapshot
import com.example.domain.GroupComparisonStats
import com.example.domain.LagResult
import com.example.ui.theme.MetricSmallMono
import com.example.ui.theme.TrackerTheme
import com.example.util.AppDate
import java.util.Locale
import kotlin.math.abs

@Composable
fun LegendDot(label: String, color: Color, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Compact 7-day graph displaying bowel health score (0–100) and ulcer severity (0–3).
 * Explicitly breaks lines across missing days so missing data is never drawn as zero.
 */
@Composable
fun CompactSevenDayChart(
    snapshots: List<DailyRecordSnapshot>,
    modifier: Modifier = Modifier
) {
    val sem = TrackerTheme.semantic
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val bowelColor = sem.good
    val ulcerColor = sem.poor

    Column(modifier = modifier.fillMaxWidth()) {
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            LegendDot("Bowel score (0–100)", bowelColor)
            LegendDot("Ulcer severity (0–3)", ulcerColor)
            LegendDot("Gap = unlogged", sem.missing)
        }
        Spacer(Modifier.height(8.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(116.dp)
        ) {
            val padX = 14.dp.toPx()
            val padTop = 10.dp.toPx()
            val padBot = 10.dp.toPx()
            val w = size.width - padX * 2
            val h = size.height - padTop - padBot

            // Horizontal reference lines (0, 50, 100)
            listOf(0f, 0.5f, 1f).forEach { frac ->
                val y = padTop + h * (1f - frac)
                drawLine(
                    color = gridColor,
                    start = Offset(padX, y),
                    end = Offset(size.width - padX, y),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = if (frac == 0.5f) PathEffect.dashPathEffect(floatArrayOf(8f, 8f)) else null
                )
            }

            if (snapshots.isEmpty()) return@Canvas
            val denom = (snapshots.size - 1).coerceAtLeast(1)

            // Draw bowel health line & points
            var prevBowel: Offset? = null
            snapshots.forEachIndexed { idx, s ->
                val x = padX + w * idx / denom
                val score = s.bowelSummary.healthScore
                if (score != null) {
                    val pt = Offset(x, padTop + h * (1f - score / 100f))
                    prevBowel?.let { prev ->
                        drawLine(bowelColor, prev, pt, strokeWidth = 2.5.dp.toPx(), cap = StrokeCap.Round)
                    }
                    drawCircle(bowelColor, radius = 4.dp.toPx(), center = pt)
                    prevBowel = pt
                } else {
                    prevBowel = null
                }
            }

            // Draw ulcer severity line & points (scaled 0..3)
            var prevUlcer: Offset? = null
            snapshots.forEachIndexed { idx, s ->
                val x = padX + w * idx / denom
                val sev = s.ulcerSeverityNumeric
                if (sev != null) {
                    val pt = Offset(x, padTop + h * (1f - (sev.toFloat() / 3f)))
                    prevUlcer?.let { prev ->
                        drawLine(ulcerColor, prev, pt, strokeWidth = 2.2.dp.toPx(), cap = StrokeCap.Round)
                    }
                    drawCircle(ulcerColor, radius = 3.5.dp.toPx(), center = pt)
                    prevUlcer = pt
                } else {
                    prevUlcer = null
                }
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            snapshots.forEach { s ->
                val day = AppDate.parseOrNull(s.dateIso)
                Text(
                    text = day?.weekdayShort()?.take(2) ?: "",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun CombinedTimelineChart(
    snapshots: List<DailyRecordSnapshot>,
    showBowel: Boolean,
    showSeverity: Boolean,
    showCount: Boolean,
    showRolling7: Boolean,
    showRolling30: Boolean,
    modifier: Modifier = Modifier
) {
    val sem = TrackerTheme.semantic
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val bowelColor = sem.good
    val sevColor = sem.poor
    val countColor = sem.trackingBlue
    val roll7Color = sem.analytics
    val roll30Color = sem.intermediate

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(190.dp)
        ) {
            val padX = 12.dp.toPx()
            val padTop = 12.dp.toPx()
            val padBot = 12.dp.toPx()
            val w = size.width - padX * 2
            val h = size.height - padTop - padBot

            listOf(0f, 0.33f, 0.66f, 1f).forEach { frac ->
                val y = padTop + h * (1f - frac)
                drawLine(
                    color = gridColor,
                    start = Offset(padX, y),
                    end = Offset(size.width - padX, y),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = if (frac in 0.1f..0.9f) PathEffect.dashPathEffect(floatArrayOf(6f, 8f)) else null
                )
            }

            if (snapshots.size < 2) return@Canvas
            val denom = (snapshots.size - 1).coerceAtLeast(1)

            fun plotSeries(color: Color, strokeWidthDp: Float, dashed: Boolean = false, drawDots: Boolean = true, valueOf: (DailyRecordSnapshot) -> Float?) {
                var prev: Offset? = null
                val pathEffect = if (dashed) PathEffect.dashPathEffect(floatArrayOf(10f, 8f)) else null
                snapshots.forEachIndexed { idx, s ->
                    val v = valueOf(s)
                    if (v != null) {
                        val pt = Offset(padX + w * idx / denom, padTop + h * (1f - v.coerceIn(0f, 1f)))
                        prev?.let { p ->
                            drawLine(color, p, pt, strokeWidth = strokeWidthDp.dp.toPx(), cap = StrokeCap.Round, pathEffect = pathEffect)
                        }
                        if (drawDots && snapshots.size <= 35) {
                            drawCircle(color, radius = 3.dp.toPx(), center = pt)
                        }
                        prev = pt
                    } else {
                        prev = null
                    }
                }
            }

            if (showCount) {
                snapshots.forEachIndexed { idx, s ->
                    val cnt = s.activeUlcerCountNumeric
                    if (cnt != null && cnt > 0) {
                        val x = padX + w * idx / denom
                        val barH = h * (cnt.toFloat() / 4f).coerceIn(0f, 1f)
                        val bw = (w / snapshots.size * 0.45f).coerceIn(3.dp.toPx(), 10.dp.toPx())
                        drawRoundRect(
                            color = countColor.copy(alpha = 0.25f),
                            topLeft = Offset(x - bw / 2f, padTop + h - barH),
                            size = Size(bw, barH),
                            cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                        )
                    }
                }
            }

            if (showBowel) plotSeries(bowelColor, 2.4f) { it.bowelSummary.healthScore?.div(100f) }
            if (showSeverity) plotSeries(sevColor, 2.2f) { it.ulcerSeverityNumeric?.div(3.0)?.toFloat() }
            if (showRolling7) plotSeries(roll7Color, 2f, dashed = true, drawDots = false) { it.rolling7Bowel?.div(100.0)?.toFloat() }
            if (showRolling30) plotSeries(roll30Color, 2f, dashed = true, drawDots = false) { it.rolling30Bowel?.div(100.0)?.toFloat() }
        }
        if (snapshots.size >= 2) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                val first = AppDate.parseOrNull(snapshots.first().dateIso)?.shortLabel() ?: snapshots.first().dateIso
                val mid = AppDate.parseOrNull(snapshots[snapshots.size / 2].dateIso)?.shortLabel() ?: ""
                val last = AppDate.parseOrNull(snapshots.last().dateIso)?.shortLabel() ?: snapshots.last().dateIso
                Text(first, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(mid, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(last, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
fun LagCorrelationBarChart(
    lagResults: List<LagResult>,
    strongestLagDays: Int?,
    modifier: Modifier = Modifier
) {
    val sem = TrackerTheme.semantic
    val gridColor = MaterialTheme.colorScheme.outline
    val inverseColor = sem.analytics
    val positiveColor = sem.trackingBlue
    val mutedBar = sem.missing.copy(alpha = 0.3f)

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
        ) {
            val midY = size.height / 2f
            val maxBar = midY - 16.dp.toPx()

            drawLine(gridColor, Offset(8.dp.toPx(), midY), Offset(size.width - 8.dp.toPx(), midY), strokeWidth = 1.dp.toPx())
            drawLine(gridColor.copy(alpha = 0.4f), Offset(8.dp.toPx(), midY - maxBar), Offset(size.width - 8.dp.toPx(), midY - maxBar), strokeWidth = 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f)))
            drawLine(gridColor.copy(alpha = 0.4f), Offset(8.dp.toPx(), midY + maxBar), Offset(size.width - 8.dp.toPx(), midY + maxBar), strokeWidth = 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f)))

            if (lagResults.isEmpty()) return@Canvas
            val slotW = size.width / lagResults.size
            lagResults.forEachIndexed { idx, lr ->
                val rho = lr.correlation.spearmanRho ?: lr.correlation.pearsonR
                val cx = slotW * idx + slotW / 2f
                val bw = (slotW * 0.52f).coerceAtMost(34.dp.toPx())
                if (rho == null) {
                    drawRoundRect(mutedBar, Offset(cx - bw / 2f, midY - 2.dp.toPx()), Size(bw, 4.dp.toPx()), CornerRadius(2.dp.toPx()))
                } else {
                    val isStrongest = lr.lagDays == strongestLagDays
                    val barH = abs(rho.toFloat()) * maxBar
                    val color = (if (rho < 0) inverseColor else positiveColor).let { if (isStrongest) it else it.copy(alpha = 0.58f) }
                    val topY = if (rho >= 0) midY - barH else midY
                    drawRoundRect(
                        color = color,
                        topLeft = Offset(cx - bw / 2f, topY),
                        size = Size(bw, barH.coerceAtLeast(3.dp.toPx())),
                        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                    )
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceAround
        ) {
            lagResults.forEach { lr ->
                val rho = lr.correlation.spearmanRho ?: lr.correlation.pearsonR
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = if (lr.lagDays == 0) "0d" else "+${lr.lagDays}d",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (lr.lagDays == strongestLagDays) sem.analytics else MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = rho?.let { String.format(Locale.US, "%.2f", it) } ?: "—",
                        style = MetricSmallMono,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
fun GroupComparisonBars(
    label: String,
    normalValue: Double?,
    poorValue: Double?,
    maxValue: Double,
    formatValue: (Double) -> String,
    modifier: Modifier = Modifier
) {
    val sem = TrackerTheme.semantic
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
        ComparisonSingleBar("Normal", normalValue, maxValue, sem.good, formatValue)
        ComparisonSingleBar("Poor", poorValue, maxValue, sem.poor, formatValue)
    }
}

@Composable
private fun ComparisonSingleBar(
    tag: String,
    value: Double?,
    maxValue: Double,
    color: Color,
    formatValue: (Double) -> String
) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text(
            text = tag,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(52.dp)
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .height(10.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            if (value != null && maxValue > 0.0) {
                val frac = (value / maxValue).toFloat().coerceIn(0f, 1f)
                Box(
                    modifier = Modifier
                        .fillMaxWidth(frac)
                        .height(10.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(color)
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Text(
            text = value?.let(formatValue) ?: "—",
            style = MetricSmallMono,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.width(44.dp)
        )
    }
}

@Composable
fun HypothesisComparisonBars(
    exposedAvg: Double?,
    unexposedAvg: Double?,
    exposedCount: Int,
    unexposedCount: Int,
    modifier: Modifier = Modifier
) {
    val maxVal = maxOf(exposedAvg ?: 0.0, unexposedAvg ?: 0.0, 1.0)
    val sem = TrackerTheme.semantic
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ComparisonSingleBar("Exposed", exposedAvg, maxVal, sem.poor) { String.format(Locale.US, "%.2f", it) }
        Text("n = $exposedCount exposed observation(s)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 52.dp))
        ComparisonSingleBar("Other", unexposedAvg, maxVal, sem.good) { String.format(Locale.US, "%.2f", it) }
        Text("n = $unexposedCount unexposed observation(s)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 52.dp))
    }
}
