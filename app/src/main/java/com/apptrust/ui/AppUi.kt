package com.apptrust.ui

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.text.format.Formatter
import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.apptrust.R
import com.apptrust.data.AppTrustDatabase
import com.apptrust.scan.AppScanner
import com.apptrust.scan.UsageAccessCheck
import com.apptrust.score.AppBehavior
import com.apptrust.score.ScoreBreakdown
import com.apptrust.score.ScoreEngine
import com.apptrust.score.Verdict
import com.apptrust.work.ScanWorker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class Tab { Home, Apps, Insights, Settings }

internal data class Scored(val app: AppBehavior, val breakdown: ScoreBreakdown)

@Composable
fun AppRoot() {
    val context = LocalContext.current
    var showOnboarding by remember { mutableStateOf(!UsageAccessCheck.isGranted(context)) }
    var tab by remember { mutableStateOf(Tab.Home) }
    var detail by remember { mutableStateOf<Scored?>(null) }
    var scanning by remember { mutableStateOf(false) }
    var results by remember { mutableStateOf<List<Scored>>(emptyList()) }
    var opsAvailable by remember { mutableStateOf(true) }

    LaunchedEffect(scanning) {
        if (scanning) {
            val scan = withContext(Dispatchers.IO) { AppScanner(context).scan(windowDays = 30) }
            opsAvailable = scan.opsAvailable
            results = scan.apps
                .map { Scored(it, ScoreEngine.score(it)) }
                .sortedBy { it.breakdown.score }
            ScanWorker.scheduleDaily(context)
            scanning = false
        }
    }
    LaunchedEffect(showOnboarding) {
        if (!showOnboarding && results.isEmpty() && !scanning) scanning = true
    }

    AppTheme {
        if (showOnboarding) {
            OnboardingFlow(onDone = { showOnboarding = false })
        } else {
            BackHandler(enabled = detail != null || tab != Tab.Home) {
                if (detail != null) detail = null else tab = Tab.Home
            }
            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                bottomBar = {
                    if (detail == null) {
                        NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                            Tab.entries.forEach { t ->
                                NavigationBarItem(
                                    selected = tab == t,
                                    onClick = { tab = t; detail = null },
                                    icon = {
                                        Icon(
                                            when (t) {
                                                Tab.Home -> Icons.Filled.Home
                                                Tab.Apps -> Icons.Filled.List
                                                Tab.Insights -> Icons.Filled.Info
                                                Tab.Settings -> Icons.Filled.Settings
                                            },
                                            contentDescription = null
                                        )
                                    },
                                    label = {
                                        Text(
                                            stringResource(
                                                when (t) {
                                                    Tab.Home -> R.string.tab_home
                                                    Tab.Apps -> R.string.tab_apps
                                                    Tab.Insights -> R.string.tab_insights
                                                    Tab.Settings -> R.string.tab_settings
                                                }
                                            ),
                                            style = AppType.label
                                        )
                                    }
                                )
                            }
                        }
                    }
                }
            ) { padding ->
                Box(
                    Modifier
                        .padding(padding)
                        .background(MaterialTheme.colorScheme.background)
                ) {
                    Crossfade(detail, animationSpec = tween(280, easing = FastOutSlowInEasing), label = "detail") { d ->
                        if (d != null) {
                            AppDetailScreen(d.app, d.breakdown, onBack = { detail = null })
                        } else {
                            Crossfade(tab, animationSpec = tween(220, easing = FastOutSlowInEasing), label = "tab") { t ->
                                when (t) {
                                    Tab.Home -> HomeTab(results, opsAvailable, onOpen = { detail = it }, onSeeAll = { tab = Tab.Apps })
                                    Tab.Apps -> AppsTab(results, onOpen = { detail = it })
                                    Tab.Insights -> InsightsTab(results, opsAvailable)
                                    Tab.Settings -> SettingsTab(onScanNow = { scanning = true })
                                }
                            }
                        }
                    }
                    if (scanning) ScanningOverlay()
                }
            }
        }
    }
}

/* ---------------- onboarding ---------------- */

@Composable
private fun OnboardingFlow(onDone: () -> Unit) {
    var step by remember { mutableIntStateOf(0) }
    val context = LocalContext.current

    Crossfade(step, label = "onboarding") { s ->
        when (s) {
            0 -> OnboardingScaffold {
                Spacer(Modifier.weight(0.5f))
                Text(stringResource(R.string.hook_headline), style = AppType.display)
                Spacer(Modifier.height(20.dp))
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = AppPalette.Worst.copy(alpha = 0.10f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("FlashMax", style = AppType.title)
                            Muted(stringResource(R.string.teaser_liner))
                        }
                        ScoreRing(8, size = 56.dp)
                    }
                }
                Spacer(Modifier.height(20.dp))
                Text(stringResource(R.string.hook_body), style = AppType.body)
                Spacer(Modifier.weight(1f))
                BigButton(stringResource(R.string.hook_cta)) { step = 1 }
                Muted(
                    stringResource(R.string.hook_sub),
                    modifier = Modifier.padding(top = 10.dp).fillMaxWidth()
                )
            }
            1 -> OnboardingScaffold {
                Text(stringResource(R.string.promise_headline), style = AppType.headline)
                Spacer(Modifier.height(24.dp))
                listOf(
                    stringResource(R.string.promise_bullet_1),
                    stringResource(R.string.promise_bullet_2),
                    stringResource(R.string.promise_bullet_3)
                ).forEach { PromisePoint(it) }
                Spacer(Modifier.weight(1f))
                BigButton(stringResource(R.string.promise_cta)) { step = 2 }
            }
            else -> {
                var checking by remember { mutableStateOf(false) }
                LaunchedEffect(checking) {
                    if (checking) {
                        delay(1000)
                        if (UsageAccessCheck.isGranted(context)) onDone() else checking = false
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
                    Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceVariant) {
                        Column(Modifier.padding(16.dp)) {
                            Text(stringResource(R.string.perm_card_title), style = AppType.title)
                            Spacer(Modifier.height(6.dp))
                            Muted(stringResource(R.string.perm_card_body))
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    BigButton(stringResource(R.string.perm_cta)) {
                        context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                        checking = true
                    }
                }
            }
        }
    }
}

@Composable
private fun PromisePoint(text: String) {
    Row(Modifier.padding(bottom = 16.dp)) {
        Text("•", style = AppType.body, fontWeight = FontWeight.Bold, modifier = Modifier.width(20.dp))
        Text(text, style = AppType.body, modifier = Modifier.weight(1f))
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
private fun OnboardingScaffold(content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(24.dp)
            .verticalScroll(rememberScrollState()),
        content = content
    )
}

/* ---------------- scanning ---------------- */

@Composable
private fun ScanningOverlay() {
    var stage by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        for (i in 1..3) {
            delay(1400)
            stage = i
        }
    }
    Box(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background.copy(alpha = 0.96f)),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            ScoreRing(50, size = 96.dp, scanning = true)
            Spacer(Modifier.height(24.dp))
            Text(
                stringResource(
                    when (stage) {
                        0 -> R.string.stage_1
                        1 -> R.string.stage_2
                        else -> R.string.stage_3
                    }
                ),
                style = AppType.body,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(8.dp))
            Muted(stringResource(R.string.hook_sub), modifier = Modifier.padding(horizontal = 32.dp))
        }
    }
}

/* ---------------- home ---------------- */

@Composable
private fun HomeTab(results: List<Scored>, opsAvailable: Boolean, onOpen: (Scored) -> Unit, onSeeAll: () -> Unit) {
    val bad = results.count { it.breakdown.verdict <= Verdict.OVERCHARGING }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column {
                Text(stringResource(R.string.app_name).uppercase(), style = AppType.label, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(6.dp))
                Text(
                    if (bad > 0) stringResource(R.string.home_hero_bad, bad) else stringResource(R.string.home_hero_good),
                    style = AppType.headline
                )
                Muted(
                    if (bad > 0) stringResource(R.string.home_hero_sub_bad) else stringResource(R.string.home_hero_sub_good),
                    modifier = Modifier.padding(top = 4.dp)
                )
                if (!opsAvailable) {
                    Spacer(Modifier.height(12.dp))
                    Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.surfaceVariant) {
                        Muted(stringResource(R.string.home_ops_fallback), modifier = Modifier.padding(12.dp))
                    }
                }
            }
        }
        val worst = results.filter { it.breakdown.verdict <= Verdict.OVERCHARGING }.take(3)
        if (worst.isNotEmpty()) {
            item { SectionLabel(stringResource(R.string.home_section_worst)) }
            items(worst) { scored ->
                OffenderCard(scored, onClick = { onOpen(scored) })
            }
            item {
                OutlinedButton(onClick = onSeeAll, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.home_see_all))
                }
            }
        }
    }
}

@Composable
private fun OffenderCard(scored: Scored, onClick: () -> Unit) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 2.dp,
        onClick = onClick
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ScoreRing(scored.breakdown.score, size = 52.dp)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(scored.app.appLabel, style = AppType.title)
                    Muted(verdictLabel(scored.breakdown.verdict))
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(oneLiner(scored), style = AppType.small)
            Spacer(Modifier.height(12.dp))
            ChipRow(scored)
            Spacer(Modifier.height(12.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                breakdownBar(stringResource(R.string.bar_exposure), scored.breakdown.exposure)
                breakdownBar(stringResource(R.string.bar_value), scored.breakdown.valueGap)
                breakdownBar(stringResource(R.string.bar_background), scored.breakdown.backgroundShare)
            }
        }
    }
}

@Composable
private fun ChipRow(scored: Scored) {
    val app = scored.app
    val location = app.access.entries.filter { ScoreEngine.opToPermission(it.key).contains("LOCATION") }.sumOf { it.value.eventCount30d }
    val contacts = app.access.entries.filter { ScoreEngine.opToPermission(it.key).contains("CONTACTS") }.sumOf { it.value.eventCount30d }
    val mic = app.access.entries.filter { ScoreEngine.opToPermission(it.key).contains("RECORD_AUDIO") }.sumOf { it.value.eventCount30d }
    val bg = app.access.values.sumOf { it.backgroundCount30d }
    val chips = buildList {
        if (location > 0) add(stringResource(R.string.chip_location, location))
        if (contacts > 0) add(stringResource(R.string.chip_contacts, contacts))
        if (mic > 0) add(stringResource(R.string.chip_mic, mic))
        if (bg > 0) add(stringResource(R.string.chip_background, bg))
    }
    if (chips.isEmpty()) return
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        chips.forEach { chip ->
            Surface(shape = RoundedCornerShape(999.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                Text(chip, style = AppType.label, modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp))
            }
        }
    }
}

/* ---------------- apps ---------------- */

@Composable
private fun AppsTab(results: List<Scored>, onOpen: (Scored) -> Unit) {
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableIntStateOf(0) }

    val filtered = results.filter { scored ->
        val matchesQuery = scored.app.appLabel.contains(query, ignoreCase = true) ||
            scored.app.packageName.contains(query, ignoreCase = true)
        val matchesFilter = when (filter) {
            1 -> scored.breakdown.verdict <= Verdict.OVERCHARGING
            2 -> scored.breakdown.verdict == Verdict.FAIR || scored.breakdown.verdict == Verdict.GOOD_DEAL
            3 -> scored.app.sessions30d == 0
            else -> true
        }
        matchesQuery && matchesFilter
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 24.dp)) {
        Text(stringResource(R.string.tab_apps), style = AppType.headline, modifier = Modifier.padding(top = 16.dp, bottom = 12.dp))
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text(stringResource(R.string.apps_search_hint), style = AppType.body) },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            singleLine = true,
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(10.dp))
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(
                stringResource(R.string.filter_all),
                stringResource(R.string.filter_overcharging),
                stringResource(R.string.filter_healthy),
                stringResource(R.string.filter_unused)
            ).forEachIndexed { i, label ->
                FilterChip(
                    selected = filter == i,
                    onClick = { filter = i },
                    label = { Text(label, style = AppType.label) }
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 16.dp)) {
            items(filtered) { scored -> AppRow(scored, onClick = { onOpen(scored) }) }
        }
    }
}

@Composable
private fun AppRow(scored: Scored, onClick: () -> Unit) {
    Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 1.dp,
        onClick = onClick
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ScoreRing(scored.breakdown.score, size = 36.dp, stroke = 3.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(scored.app.appLabel, style = AppType.body, maxLines = 1)
                Muted(verdictLabel(scored.breakdown.verdict))
            }
            if (scored.app.access.values.any { it.backgroundCount30d > 0 }) {
                Text("🌙", style = AppType.body)
            }
        }
    }
}

/* ---------------- insights ---------------- */

@Composable
private fun InsightsTab(results: List<Scored>, opsAvailable: Boolean) {
    val hours = IntArray(24)
    var totalEvents = 0
    var bgApps = 0
    results.forEach { scored ->
        for (h in 0 until 24) hours[h] += scored.app.hourHistogram[h]
        totalEvents += scored.app.access.values.sumOf { it.eventCount30d }
        if (scored.app.access.values.any { it.backgroundCount30d > 0 }) bgApps += 1
    }
    val topStorage = results.filter { it.app.appSizeBytes > 0 }.sortedByDescending { it.app.appSizeBytes }.take(3)
    val context = LocalContext.current

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { Text(stringResource(R.string.tab_insights), style = AppType.headline) }
        item {
            InsightCard(title = stringResource(R.string.ins_clock_title), subtitle = stringResource(R.string.ins_clock_sub)) {
                if (totalEvents > 0) Clock24(hours) else Muted(stringResource(R.string.ins_clock_none))
            }
        }
        item {
            InsightCard(title = stringResource(R.string.ins_numbers_title), subtitle = stringResource(R.string.ins_numbers_sub)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    StatCellL("$totalEvents", stringResource(R.string.ins_total_events))
                    StatCellL("$bgApps", stringResource(R.string.ins_bg_apps))
                }
            }
        }
        item {
            InsightCard(title = stringResource(R.string.ins_storage_title), subtitle = stringResource(R.string.ins_storage_sub)) {
                if (topStorage.isEmpty()) Muted(stringResource(R.string.ins_storage_none)) else
                    Column {
                        topStorage.forEach { scored ->
                            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(scored.app.appLabel, style = AppType.body, modifier = Modifier.weight(1f), maxLines = 1)
                                Text(Formatter.formatFileSize(context, scored.app.appSizeBytes), style = AppType.label, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
            }
        }
        if (!opsAvailable) {
            item {
                Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceVariant) {
                    Muted(stringResource(R.string.home_ops_fallback), modifier = Modifier.padding(14.dp))
                }
            }
        }
    }
}

@Composable
private fun InsightCard(title: String, subtitle: String, content: @Composable ColumnScope.() -> Unit) {
    Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surface, shadowElevation = 2.dp) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Text(title, style = AppType.title)
            Muted(subtitle, modifier = Modifier.padding(top = 2.dp, bottom = 12.dp))
            content()
        }
    }
}

@Composable
private fun StatCellL(value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = AppType.headline)
        Muted(label, modifier = Modifier.padding(top = 2.dp))
    }
}

/* ---------------- settings ---------------- */

@Composable
private fun SettingsTab(onScanNow: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var confirmErase by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { Text(stringResource(R.string.tab_settings), style = AppType.headline) }
        item {
            InsightCard(title = stringResource(R.string.set_principles_title), subtitle = stringResource(R.string.set_principles_sub)) {
                Column {
                    stringResource(R.string.set_principle_1).let { PrincipleRow(it) }
                    stringResource(R.string.set_principle_2).let { PrincipleRow(it) }
                    stringResource(R.string.set_principle_3).let { PrincipleRow(it) }
                }
            }
        }
        item {
            Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surface, shadowElevation = 2.dp) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(onClick = onScanNow, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.set_scan_now))
                    }
                    Text(
                        stringResource(R.string.set_digest),
                        style = AppType.body,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        item {
            Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surface, shadowElevation = 2.dp) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(stringResource(R.string.set_data_title), style = AppType.title)
                    Muted(stringResource(R.string.set_data_sub))
                    OutlinedButton(
                        onClick = { confirmErase = true },
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(stringResource(R.string.set_erase)) }
                }
            }
        }
        item { Muted(stringResource(R.string.set_footer)) }
    }

    if (confirmErase) {
        AlertDialog(
            onDismissRequest = { confirmErase = false },
            title = { Text(stringResource(R.string.set_erase_confirm_title)) },
            text = { Text(stringResource(R.string.set_erase_confirm_body)) },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        val db = AppTrustDatabase.get(context)
                        db.dao().clearEvents()
                        db.dao().clearSnapshots()
                    }
                    confirmErase = false
                }) { Text(stringResource(R.string.set_erase_yes)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmErase = false }) { Text(stringResource(R.string.set_erase_no)) }
            }
        )
    }
}

@Composable
private fun PrincipleRow(text: String) {
    Row(Modifier.padding(bottom = 8.dp)) {
        Text("✓", style = AppType.body, fontWeight = FontWeight.Bold, color = AppPalette.Good, modifier = Modifier.width(24.dp))
        Text(text, style = AppType.small, modifier = Modifier.weight(1f))
    }
}

/* ---------------- shared bits ---------------- */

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
