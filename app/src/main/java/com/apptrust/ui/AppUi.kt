package com.apptrust.ui

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.apptrust.R
import com.apptrust.scan.AppScanner
import com.apptrust.scan.UsageAccessCheck
import com.apptrust.score.AppBehavior
import com.apptrust.score.ScoreBreakdown
import com.apptrust.score.ScoreEngine
import com.apptrust.score.Verdict
import com.apptrust.work.ScanWorker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private enum class Screen { Hook, Promise, Permission, Scanning, Home }

private data class Scored(val app: AppBehavior, val breakdown: ScoreBreakdown)

@Composable
fun AppRoot() {
    var screen by remember { mutableStateOf(Screen.Hook) }
    var results by remember { mutableStateOf<List<Scored>?>(null) }
    var opsAvailable by remember { mutableStateOf(true) }
    val context = LocalContext.current

    AppTheme {
        Crossfade(targetState = screen, animationSpec = tween(350, easing = FastOutSlowInEasing)) { s ->
            when (s) {
                Screen.Hook -> HookScreen { screen = Screen.Promise }
                Screen.Promise -> PromiseScreen { screen = Screen.Permission }
                Screen.Permission -> PermissionScreen { screen = Screen.Scanning }
                Screen.Scanning -> {
                    LaunchedEffect(Unit) {
                        val scan = withContext(Dispatchers.IO) {
                            AppScanner(context).scan(windowDays = 30)
                        }
                        opsAvailable = scan.opsAvailable
                        results = scan.apps
                            .map { Scored(it, ScoreEngine.score(it)) }
                            .sortedBy { it.breakdown.score }
                        ScanWorker.scheduleDaily(context)
                        screen = Screen.Home
                    }
                    ScanningScreen()
                }
                Screen.Home -> HomeScreen(
                    results = results.orEmpty(),
                    opsAvailable = opsAvailable
                )
            }
        }
    }
}

/* ---------------- onboarding ---------------- */

@Composable
private fun HookScreen(onNext: () -> Unit) {
    OnboardingScaffold {
        Spacer(Modifier.weight(0.6f))
        Text(stringResource(R.string.hook_headline), style = AppType.display)
        Spacer(Modifier.height(20.dp))
        HookTeaserCard()
        Spacer(Modifier.height(20.dp))
        Text(stringResource(R.string.hook_body), style = AppType.body)
        Spacer(Modifier.weight(1f))
        BigButton(stringResource(R.string.hook_cta), onNext)
        Text(
            stringResource(R.string.hook_sub),
            style = AppType.muted,
            modifier = Modifier.padding(top = 10.dp).fillMaxWidth(),
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun HookTeaserCard() {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = AppPalette.Worst.copy(alpha = 0.08f),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        border = null,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text("BargainCart", style = AppType.title)
                Text(stringResource(R.string.teaser_liner), style = AppType.muted)
            }
            ScoreRing(score = 8, size = 56.dp)
        }
    }
}

@Composable
private fun PromiseScreen(onNext: () -> Unit) {
    OnboardingScaffold {
        Text(stringResource(R.string.promise_headline), style = AppType.headline)
        Spacer(Modifier.height(24.dp))
        PromiseRow("📊", stringResource(R.string.promise_bullet_1))
        PromiseRow("🕒", stringResource(R.string.promise_bullet_2))
        PromiseRow("🔒", stringResource(R.string.promise_bullet_3))
        Spacer(Modifier.weight(1f))
        BigButton(stringResource(R.string.promise_cta), onNext)
    }
}

@Composable
private fun PromiseRow(glyph: String, text: String) {
    Row(Modifier.padding(bottom = 16.dp)) {
        Text(glyph, style = AppType.body, modifier = Modifier.width(32.dp))
        Text(text, style = AppType.body, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun PermissionScreen(onGranted: () -> Unit) {
    val context = LocalContext.current
    var checking by remember { mutableStateOf(false) }

    LaunchedEffect(checking) {
        if (checking) {
            delay(1000)
            if (UsageAccessCheck.isGranted(context)) onGranted() else checking = false
        }
    }

    OnboardingScaffold {
        Text(stringResource(R.string.perm_headline), style = AppType.headline)
        Spacer(Modifier.height(12.dp))
        Text(stringResource(R.string.perm_body), style = AppType.body)
        Spacer(Modifier.height(24.dp))
        PermissionPoint(stringResource(R.string.perm_will_do), positive = true)
        PermissionPoint(stringResource(R.string.perm_never_1), positive = false)
        PermissionPoint(stringResource(R.string.perm_never_2), positive = false)
        PermissionPoint(stringResource(R.string.perm_never_3), positive = false)
        Spacer(Modifier.height(20.dp))
        Surface(
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(16.dp)) {
                Text(stringResource(R.string.perm_card_title), style = AppType.title)
                Spacer(Modifier.height(6.dp))
                Text(stringResource(R.string.perm_card_body), style = AppType.muted)
            }
        }
        Spacer(Modifier.weight(1f))
        BigButton(stringResource(R.string.perm_cta)) {
            context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
            checking = true
        }
    }
}

@Composable
private fun PermissionPoint(text: String, positive: Boolean) {
    Row(Modifier.padding(bottom = 12.dp)) {
        Text(
            if (positive) "✓" else "✗",
            style = AppType.body,
            fontWeight = FontWeight.Bold,
            color = if (positive) AppPalette.Good else AppPalette.Worst,
            modifier = Modifier.width(28.dp)
        )
        Text(text, style = AppType.small, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun ScanningScreen() {
    var stage by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        for (i in 1..3) {
            delay(1400)
            stage = i
        }
    }
    OnboardingScaffold(centered = true) {
        ScoreRing(score = 50, size = 96.dp, scanning = true)
        Spacer(Modifier.height(24.dp))
        Text(
            stringResource(
                when (stage) {
                    0 -> R.string.stage_1
                    1 -> R.string.stage_2
                    else -> R.string.stage_3
                }
            ),
            style = AppType.body, textAlign = TextAlign.Center
        )
    }
}

/* ---------------- home / report ---------------- */

@Composable
private fun HomeScreen(results: List<Scored>, opsAvailable: Boolean) {
    val context = LocalContext.current
    val bad = results.count { it.breakdown.verdict <= Verdict.OVERCHARGING }

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(Modifier.padding(horizontal = 24.dp, vertical = 20.dp)) {
            Text(stringResource(R.string.app_name).uppercase(), style = AppType.label, color = AppPalette.InkSoft)
            Spacer(Modifier.height(6.dp))
            Text(
                if (bad > 0) stringResource(R.string.home_hero_bad, bad) 
                else stringResource(R.string.home_hero_good),
                style = AppType.headline
            )
            Spacer(Modifier.height(4.dp))
            Text(
                if (bad > 0) stringResource(R.string.home_hero_sub_bad)
                else stringResource(R.string.home_hero_sub_good),
                style = AppType.muted
            )
            if (!opsAvailable) {
                Spacer(Modifier.height(12.dp))
                Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.surfaceVariant) {
                    Text(
                        stringResource(R.string.home_ops_fallback),
                        style = AppType.small,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        }

        LazyColumn(
            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(results.filter { it.breakdown.verdict <= Verdict.OVERCHARGING }.take(3)) { scored ->
                OffenderCard(scored) {
                    context.startActivity(
                        Intent(
                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.parse("package:${scored.app.packageName}")
                        )
                    )
                }
            }
            item {
                Text(
                    stringResource(R.string.home_all_title),
                    style = AppType.label,
                    color = AppPalette.InkSoft,
                    modifier = Modifier.padding(top = 8.dp, bottom = 4.dp)
                )
            }
            items(results) { scored -> AppRow(scored) }
        }
    }
}

@Composable
private fun OffenderCard(scored: Scored, onOpen: () -> Unit) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp,
        shadowElevation = 2.dp,
        onClick = onOpen
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ScoreRing(scored.breakdown.score, size = 52.dp)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(scored.app.appLabel, style = AppType.title)
                    Text(verdictLabel(scored.breakdown.verdict), style = AppType.muted)
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(oneLiner(scored), style = AppType.small)
            Spacer(Modifier.height(12.dp))
            ChipRow(scored)
            Spacer(Modifier.height(12.dp))
            BreakdownBars(scored.breakdown)
        }
    }
}

@Composable
private fun ChipRow(scored: Scored) {
    val app = scored.app
    val location = app.access.entries
        .filter { ScoreEngine.opToPermission(it.key).contains("LOCATION") }
        .sumOf { it.value.eventCount30d }
    val contacts = app.access.entries
        .filter { ScoreEngine.opToPermission(it.key).contains("CONTACTS") }
        .sumOf { it.value.eventCount30d }
    val mic = app.access.entries
        .filter { ScoreEngine.opToPermission(it.key).contains("RECORD_AUDIO") }
        .sumOf { it.value.eventCount30d }
    val bg = app.access.values.sumOf { it.backgroundCount30d }
    val chips = buildList {
        if (location > 0) add(stringResource(R.string.chip_location, location))
        if (contacts > 0) add(stringResource(R.string.chip_contacts, contacts))
        if (mic > 0) add(stringResource(R.string.chip_mic, mic))
        if (bg > 0) add(stringResource(R.string.chip_background, bg))
    }
    if (chips.isEmpty()) return
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        chips.take(3).forEach { chip ->
            Surface(shape = RoundedCornerShape(999.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                Text(chip, style = AppType.label, modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp))
            }
        }
    }
}

@Composable
private fun BreakdownBars(b: ScoreBreakdown) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        BreakdownBar(stringResource(R.string.bar_exposure), b.exposure)
        BreakdownBar(stringResource(R.string.bar_value), b.valueGap)
        BreakdownBar(stringResource(R.string.bar_background), b.backgroundShare)
    }
}

@Composable
private fun BreakdownBar(label: String, fraction: Double) {
    Column {
        Row(Modifier.fillMaxWidth()) {
            Text(label, style = AppType.label, color = AppPalette.InkSoft)
        }
        Spacer(Modifier.height(4.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(AppPalette.Track)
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
private fun AppRow(scored: Scored) {
    val context = LocalContext.current
    Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 1.dp,
        onClick = {
            context.startActivity(
                Intent(
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:${scored.app.packageName}")
                )
            )
        }
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ScoreRing(scored.breakdown.score, size = 36.dp, stroke = 3.dp)
            Spacer(Modifier.width(12.dp))
            Text(scored.app.appLabel, style = AppType.body, modifier = Modifier.weight(1f), maxLines = 1)
            Text(verdictLabel(scored.breakdown.verdict), style = AppType.label, color = AppPalette.InkSoft)
        }
    }
}

/* ---------------- shared components ---------------- */

@Composable
private fun verdictColor(v: Verdict): Color = when (v) {
    Verdict.WORST_OFFENDER -> AppPalette.Worst
    Verdict.OVERCHARGING -> AppPalette.Over
    Verdict.FAIR -> AppPalette.Fair
    Verdict.GOOD_DEAL -> AppPalette.Good
}

@Composable
private fun verdictLabel(v: Verdict): String = stringResource(
    when (v) {
        Verdict.WORST_OFFENDER -> R.string.verdict_worst
        Verdict.OVERCHARGING -> R.string.verdict_over
        Verdict.FAIR -> R.string.verdict_fair
        Verdict.GOOD_DEAL -> R.string.verdict_good
    }
)

@Composable
private fun ScoreRing(score: Int, size: Dp, stroke: Dp = 5.dp, scanning: Boolean = false) {
    val progress by animateFloatAsState(
        targetValue = if (scanning) 1f else score / 100f,
        animationSpec = tween(900, easing = FastOutSlowInEasing),
        label = "ringProgress"
    )
    val color = if (scanning) AppPalette.Navy else verdictColor(
        when {
            score >= 75 -> Verdict.GOOD_DEAL
            score >= 50 -> Verdict.FAIR
            score >= 25 -> Verdict.OVERCHARGING
            else -> Verdict.WORST_OFFENDER
        }
    )
    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(size)) {
        Canvas(Modifier.fillMaxSize()) {
            val strokePx = stroke.toPx()
            drawArc(
                color = AppPalette.Track,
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

@Composable
private fun oneLiner(scored: Scored): String {
    val app = scored.app
    val location = app.access.entries
        .filter { ScoreEngine.opToPermission(it.key).contains("LOCATION") }
        .sumOf { it.value.eventCount30d }
    val contacts = app.access.entries
        .filter { ScoreEngine.opToPermission(it.key).contains("CONTACTS") }
        .sumOf { it.value.eventCount30d }
    val background = app.access.values.sumOf { it.backgroundCount30d }
    return if (!app.opsAvailable) {
        stringResource(R.string.liner_may, app.grantedSensitivePermissions.size)
    } else when {
        location > 0 && app.sessions30d <= 2 ->
            stringResource(R.string.liner_location, location, app.sessions30d)
        contacts > 0 ->
            stringResource(R.string.liner_contacts, contacts)
        background > 0 ->
            stringResource(R.string.liner_background, background)
        else ->
            stringResource(R.string.liner_generic, app.sessions30d)
    }
}

@Composable
private fun OnboardingScaffold(centered: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(24.dp)
            .let { if (centered) it else it.verticalScroll(rememberScrollState()) },
        horizontalAlignment = if (centered) Alignment.CenterHorizontally else Alignment.Start,
        verticalArrangement = if (centered) Arrangement.Center else Arrangement.Top,
        content = content
    )
}

@Composable
private fun BigButton(text: String, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().height(56.dp),
        shape = MaterialTheme.shapes.medium,
        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
    ) {
        Text(text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
    }
}
