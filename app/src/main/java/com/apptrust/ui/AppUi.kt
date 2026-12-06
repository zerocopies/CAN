package com.apptrust.ui

import android.content.Intent
import android.net.Uri
import android.provider.Settings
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
import kotlinx.coroutines.withContext

private enum class Screen { Hook, Promise, Permission, Scanning, Home }

private data class Scored(val app: AppBehavior, val breakdown: ScoreBreakdown)

@Composable
fun AppRoot() {
    var screen by remember { mutableStateOf(Screen.Hook) }
    var results by remember { mutableStateOf<List<Scored>?>(null) }
    var opsAvailable by remember { mutableStateOf(true) }
    val context = LocalContext.current

    MaterialTheme(colorScheme = AppColors) {
        when (screen) {
            Screen.Hook -> HookScreen { screen = Screen.Promise }
            Screen.Promise -> PromiseScreen { screen = Screen.Permission }
            Screen.Permission -> PermissionScreen(
                onGranted = { screen = Screen.Scanning }
            )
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

@Composable
private fun HookScreen(onNext: () -> Unit) {
    OnboardingScaffold {
        Text(stringResource(R.string.hook_headline), style = AppType.headline)
        Spacer(Modifier.height(16.dp))
        Text(stringResource(R.string.hook_body), style = AppType.body)
        Spacer(Modifier.weight(1f))
        BigButton(stringResource(R.string.hook_cta), onNext)
        Text(stringResource(R.string.hook_sub), style = AppType.muted, modifier = Modifier.padding(top = 8.dp))
    }
}

@Composable
private fun PromiseScreen(onNext: () -> Unit) {
    OnboardingScaffold {
        Text(stringResource(R.string.promise_headline), style = AppType.headline)
        Spacer(Modifier.height(16.dp))
        Text(stringResource(R.string.promise_bullet_1), style = AppType.body)
        Spacer(Modifier.height(8.dp))
        Text(stringResource(R.string.promise_bullet_2), style = AppType.body)
        Spacer(Modifier.height(8.dp))
        Text(stringResource(R.string.promise_bullet_3), style = AppType.body)
        Spacer(Modifier.weight(1f))
        BigButton(stringResource(R.string.promise_cta), onNext)
    }
}

@Composable
private fun PermissionScreen(onGranted: () -> Unit) {
    val context = LocalContext.current
    var checking by remember { mutableStateOf(false) }

    LaunchedEffect(checking) {
        if (checking) {
            kotlinx.coroutines.delay(1000)
            if (UsageAccessCheck.isGranted(context)) onGranted() else checking = false
        }
    }

    OnboardingScaffold {
        Text(stringResource(R.string.perm_headline), style = AppType.headline)
        Spacer(Modifier.height(16.dp))
        Text(stringResource(R.string.perm_body), style = AppType.body)
        Spacer(Modifier.height(16.dp))
        Text(stringResource(R.string.perm_will_do), style = AppType.body)
        Text(stringResource(R.string.perm_never_1), style = AppType.body)
        Text(stringResource(R.string.perm_never_2), style = AppType.body)
        Text(stringResource(R.string.perm_never_3), style = AppType.body)
        Spacer(Modifier.height(16.dp))
        JustificationCard()
        Spacer(Modifier.weight(1f))
        BigButton(stringResource(R.string.perm_cta)) {
            context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
            checking = true
        }
    }
}

@Composable
private fun JustificationCard() {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(stringResource(R.string.perm_card_title), style = AppType.cardTitle)
            Spacer(Modifier.height(8.dp))
            Text(stringResource(R.string.perm_card_body), style = AppType.muted)
        }
    }
}

@Composable
private fun ScanningScreen() {
    OnboardingScaffold(centered = true) {
        Text(stringResource(R.string.scan_headline), style = AppType.headline, textAlign = TextAlign.Center)
        Spacer(Modifier.height(16.dp))
        CircularProgressIndicator()
    }
}

@Composable
private fun HomeScreen(results: List<Scored>, opsAvailable: Boolean) {
    val context = LocalContext.current
    val worst = results.take(3)
    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(24.dp)
    ) {
        Text(stringResource(R.string.home_headline, results.count { it.breakdown.verdict <= Verdict.OVERCHARGING }), style = AppType.headline)
        if (!opsAvailable) {
            Spacer(Modifier.height(8.dp))
            Text(stringResource(R.string.home_ops_fallback), style = AppType.muted)
        }
        Spacer(Modifier.height(16.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            items(worst) { scored -> OffenderCard(scored) }
            item {
                Text(stringResource(R.string.home_all_title), style = AppType.cardTitle, modifier = Modifier.padding(top = 12.dp))
            }
            items(results) { scored ->
                AppRow(scored) {
                    context.startActivity(
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${scored.app.packageName}"))
                    )
                }
            }
        }
    }
}

@Composable
private fun OffenderCard(scored: Scored) {
    Surface(shape = RoundedCornerShape(12.dp), color = verdictColor(scored.breakdown.verdict)) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${scored.breakdown.score}", fontSize = 32.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(scored.app.appLabel, style = AppType.cardTitle)
                    Text(verdictLabel(scored.breakdown.verdict), style = AppType.muted)
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(oneLiner(scored), style = AppType.body)
        }
    }
}

@Composable
private fun AppRow(scored: Scored, onClick: () -> Unit) {
    Surface(shape = RoundedCornerShape(8.dp), color = MaterialTheme.colorScheme.surfaceVariant, onClick = onClick) {
        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("${scored.breakdown.score}", fontWeight = FontWeight.Bold, modifier = Modifier.width(36.dp))
            Text(scored.app.appLabel, style = AppType.body, modifier = Modifier.weight(1f))
            Text(verdictLabel(scored.breakdown.verdict), style = AppType.muted)
        }
    }
}

@Composable
private fun verdictColor(v: Verdict): Color = when (v) {
    Verdict.WORST_OFFENDER -> Color(0xFFB3261E).copy(alpha = 0.12f)
    Verdict.OVERCHARGING -> Color(0xFFE65100).copy(alpha = 0.12f)
    Verdict.FAIR -> Color(0xFFF9A825).copy(alpha = 0.12f)
    Verdict.GOOD_DEAL -> Color(0xFF2E7D32).copy(alpha = 0.12f)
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
        modifier = Modifier.fillMaxWidth().height(52.dp),
        shape = RoundedCornerShape(12.dp)
    ) {
        Text(text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
    }
}

private object AppType {
    val headline = TextStyle(fontSize = 28.sp, fontWeight = FontWeight.Bold, lineHeight = 34.sp)
    val body = TextStyle(fontSize = 16.sp, lineHeight = 24.sp)
    val muted = TextStyle(fontSize = 14.sp, color = Color.Gray, lineHeight = 20.sp)
    val cardTitle = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
}

private val AppColors = lightColorScheme(
    primary = Color(0xFF0B1F3A),
    background = Color(0xFFFAFAF8)
)
