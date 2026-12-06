package com.apptrust.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.apptrust.R
import com.apptrust.score.Verdict
import kotlin.math.roundToInt

@Composable
fun Muted(text: String, modifier: Modifier = Modifier) = Text(
    text,
    style = AppType.muted,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
    modifier = modifier
)

fun verdictColor(v: Verdict): Color = when (v) {
    Verdict.WORST_OFFENDER -> AppPalette.Worst
    Verdict.OVERCHARGING -> AppPalette.Over
    Verdict.FAIR -> AppPalette.Fair
    Verdict.GOOD_DEAL -> AppPalette.Good
}

fun verdictColorForScore(score: Int): Color = verdictColor(
    when {
        score >= 75 -> Verdict.GOOD_DEAL
        score >= 50 -> Verdict.FAIR
        score >= 25 -> Verdict.OVERCHARGING
        else -> Verdict.WORST_OFFENDER
    }
)

@Composable
fun ScoreRing(score: Int, size: Dp, stroke: Dp = 5.dp, scanning: Boolean = false) {
    val progress by animateFloatAsState(
        targetValue = if (scanning) 1f else score / 100f,
        animationSpec = tween(900, easing = FastOutSlowInEasing),
        label = "ringProgress"
    )
    val color = if (scanning) MaterialTheme.colorScheme.primary else verdictColorForScore(score)
    val track = MaterialTheme.colorScheme.surfaceVariant
    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(size)) {
        Canvas(Modifier.fillMaxSize()) {
            val strokePx = stroke.toPx()
            drawArc(
                color = track,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                style = Stroke(strokePx, cap = StrokeCap.Round)
            )
            drawArc(
                color = color,
                startAngle = -90f,
                sweepAngle = 360f * progress,
                useCenter = false,
                style = Stroke(strokePx, cap = StrokeCap.Round)
            )
        }
        if (!scanning) {
            Text(
                "$score",
                style = AppType.title.copy(fontSize = (size.value / 3.1f).sp),
                fontWeight = FontWeight.Bold
            )
        }
    }
}

/** 24-bar chart of access events by hour of day. Night hours (23,0-5) highlighted red. */
@Composable
fun Clock24(hours: IntArray, modifier: Modifier = Modifier) {
    val max = (hours.maxOrNull() ?: 0).coerceAtLeast(1)
    val normal = MaterialTheme.colorScheme.primary
    val night = AppPalette.Worst
    val track = MaterialTheme.colorScheme.surfaceVariant
    val nightBand = night.copy(alpha = 0.07f)
    Canvas(modifier.fillMaxWidth().height(96.dp)) {
        val barW = size.width / 24f
        drawRect(
            color = nightBand,
            topLeft = Offset(0f, 0f),
            size = androidx.compose.ui.geometry.Size(6 * barW, size.height)
        )
        drawRect(
            color = nightBand,
            topLeft = Offset(23 * barW, 0f),
            size = androidx.compose.ui.geometry.Size(barW, size.height)
        )
        drawRect(color = track, topLeft = Offset(0f, size.height - 1.dp.toPx()), size = androidx.compose.ui.geometry.Size(size.width, 1.dp.toPx()))
        for (h in 0 until 24) {
            val v = hours[h].toFloat() / max
            val barH = (4.dp.toPx()) + v * (size.height - 6.dp.toPx())
            val color = if (h in 0..5 || h == 23) night else normal
            drawRect(
                color = color,
                topLeft = Offset(h * barW + 1.dp.toPx(), size.height - barH),
                size = androidx.compose.ui.geometry.Size(barW - 2.dp.toPx(), barH)
            )
        }
    }
}

@Composable
fun Sparkline(scores: List<Int>, modifier: Modifier = Modifier) {
    if (scores.size < 2) return
    val color = MaterialTheme.colorScheme.primary
    val track = MaterialTheme.colorScheme.surfaceVariant
    Canvas(modifier.fillMaxWidth().height(48.dp)) {
        drawRect(color = track, topLeft = Offset(0f, size.height - 1.dp.toPx()), size = androidx.compose.ui.geometry.Size(size.width, 1.dp.toPx()))
        val stepX = size.width / (scores.size - 1)
        val path = Path()
        scores.forEachIndexed { i, s ->
            val y = size.height * (1f - s / 100f)
            if (i == 0) path.moveTo(0f, y) else path.lineTo(i * stepX, y)
        }
        drawPath(path, color = color, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))
    }
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = AppType.label,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.padding(top = 20.dp, bottom = 8.dp)
    )
}

@Composable
fun VerdictPill(v: Verdict, label: String) {
    Surface(shape = RoundedCornerShape(999.dp), color = verdictColor(v).copy(alpha = 0.12f)) {
        Text(
            label,
            style = AppType.label,
            color = verdictColor(v),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}

@Composable
fun BigButton(text: String, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().height(56.dp),
        shape = MaterialTheme.shapes.medium,
        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
    ) {
        Text(text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun breakdownBar(label: String, fraction: Double) {
    val pct = (fraction * 100).roundToInt().coerceIn(2, 100)
    Column {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = AppType.label, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("$pct%", style = AppType.label, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(4.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Box(
                Modifier
                    .fillMaxWidth(fraction.toFloat().coerceIn(0.02f, 1f))
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(999.dp))
                    .background(AppPalette.Over)
            )
        }
    }
}

@Composable
fun verdictLabel(v: Verdict): String = stringResource(
    when (v) {
        Verdict.WORST_OFFENDER -> R.string.verdict_worst
        Verdict.OVERCHARGING -> R.string.verdict_over
        Verdict.FAIR -> R.string.verdict_fair
        Verdict.GOOD_DEAL -> R.string.verdict_good
    }
)
