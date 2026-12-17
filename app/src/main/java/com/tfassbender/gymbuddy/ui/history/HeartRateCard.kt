package com.tfassbender.gymbuddy.ui.history

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.tfassbender.gymbuddy.R
import com.tfassbender.gymbuddy.domain.Formatting
import com.tfassbender.gymbuddy.domain.HeartRateSample
import com.tfassbender.gymbuddy.domain.HeartRateStats
import com.tfassbender.gymbuddy.domain.Session
import com.tfassbender.gymbuddy.ui.common.SectionCard
import kotlin.math.abs

/** No readings for longer than this (watch taken off, no contact) is a gap in the line, not a straight connection. */
private const val MAX_GAP_MS = 60_000L

/** The heart rate of a finished workout: average, minimum and maximum, and the course over time. */
@Composable
internal fun HeartRateCard(session: Session, samples: List<HeartRateSample>) {
    val stats = HeartRateStats.of(samples) ?: return
    var selected by remember(samples) { mutableStateOf<HeartRateSample?>(null) }
    SectionCard {
        Row(Modifier.fillMaxWidth()) {
            Text(
                stringResource(R.string.heart_rate),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            // The touched point of the graph, e.g. "12:35 · 128 bpm"; the time counts from the start.
            selected?.let {
                Text(
                    stringResource(R.string.heart_rate_at, minutesSeconds(it.time - session.startedAt), it.bpm),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Stat(stringResource(R.string.heart_rate_average), stats.average, Modifier.weight(1f))
            Stat(stringResource(R.string.heart_rate_min), stats.min, Modifier.weight(1f))
            Stat(stringResource(R.string.heart_rate_max), stats.max, Modifier.weight(1f))
        }
        HeartRateGraph(session.startedAt, session.endedAt, samples, stats, selected, onSelect = { selected = it })
    }
}

@Composable
private fun Stat(label: String, bpm: Int, modifier: Modifier) {
    Column(modifier) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(stringResource(R.string.heart_rate_bpm, bpm), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    }
}

/** Maps time and bpm to the pixels of the plot area (right of the bpm labels, above the time labels). */
private class Plot(val left: Float, val right: Float, val top: Float, val bottom: Float, val start: Long, val end: Long, val minBpm: Int, val maxBpm: Int) {
    fun x(time: Long) = left + (right - left) * (time - start) / (end - start).coerceAtLeast(1)
    fun y(bpm: Int) = bottom - (bottom - top) * (bpm - minBpm) / (maxBpm - minBpm).coerceAtLeast(1)
    fun time(x: Float) = start + ((x - left) / (right - left) * (end - start)).toLong()
}

/** One line over the whole workout. Touch it or drag sideways to read single values. */
@Composable
private fun HeartRateGraph(
    start: Long,
    end: Long,
    samples: List<HeartRateSample>,
    stats: HeartRateStats,
    selected: HeartRateSample?,
    onSelect: (HeartRateSample) -> Unit,
) {
    val measurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
    val lineColor = MaterialTheme.colorScheme.primary
    val gridColor = MaterialTheme.colorScheme.outline
    val surface = MaterialTheme.colorScheme.surfaceContainer
    val description = stringResource(R.string.heart_rate_graph, stats.average, stats.min, stats.max)
    // Whole steps of 20 bpm around the values; the axis does not start at 0, where no heart rate ever is.
    val minBpm = stats.min / 20 * 20
    val maxBpm = ((stats.max + 19) / 20 * 20).coerceAtLeast(minBpm + 20)

    fun Density.plot(width: Float, height: Float) =
        Plot(32.dp.toPx(), width - 4.dp.toPx(), 8.dp.toPx(), height - 20.dp.toPx(), start, end, minBpm, maxBpm)

    Canvas(
        Modifier
            .fillMaxWidth()
            .padding(top = 12.dp)
            .height(180.dp)
            .semantics { contentDescription = description }
            .pointerInput(samples) {
                val plot = plot(size.width.toFloat(), size.height.toFloat())
                fun select(x: Float) {
                    val time = plot.time(x)
                    onSelect(samples.minBy { abs(it.time - time) })
                }
                awaitEachGesture {
                    val down = awaitFirstDown()
                    select(down.position.x)
                    // Only sideways drags are taken, so the screen still scrolls when dragging up or down here.
                    val drag = awaitHorizontalTouchSlopOrCancellation(down.id) { change, _ -> change.consume() }
                    if (drag != null) horizontalDrag(drag.id) { select(it.position.x); it.consume() }
                }
            },
    ) {
        val plot = plot(size.width, size.height)
        val bpmStep = if (maxBpm - minBpm > 80) 40 else 20
        for (bpm in minBpm..maxBpm step bpmStep) {
            val y = plot.y(bpm)
            drawLine(gridColor, Offset(plot.left, y), Offset(plot.right, y), strokeWidth = 1.dp.toPx())
            val label = measurer.measure("$bpm", labelStyle)
            drawText(label, topLeft = Offset(plot.left - label.size.width - 6.dp.toPx(), y - label.size.height / 2))
        }
        // Start, middle and end of the workout in minutes.
        listOf(0f, 0.5f, 1f).forEach { part ->
            val label = measurer.measure(minutesSeconds(((end - start) * part).toLong()), labelStyle)
            val x = plot.left + (plot.right - plot.left) * part - label.size.width * part
            drawText(label, topLeft = Offset(x, size.height - label.size.height))
        }
        val path = Path()
        samples.forEachIndexed { index, sample ->
            val x = plot.x(sample.time)
            val y = plot.y(sample.bpm)
            val previous = samples.getOrNull(index - 1)
            if (previous == null || sample.time - previous.time > MAX_GAP_MS) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(path, lineColor, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        // A single reading has no line, so show it as a dot.
        if (samples.size == 1) drawCircle(lineColor, 4.dp.toPx(), Offset(plot.x(samples[0].time), plot.y(samples[0].bpm)))
        selected?.let {
            val point = Offset(plot.x(it.time), plot.y(it.bpm))
            drawLine(labelStyle.color, Offset(point.x, plot.top), Offset(point.x, plot.bottom), strokeWidth = 1.dp.toPx())
            drawCircle(surface, 6.dp.toPx(), point)
            drawCircle(lineColor, 4.dp.toPx(), point)
        }
    }
}

private fun minutesSeconds(ms: Long): String = Formatting.minutesSeconds((ms / 1000).toInt())
