package com.apptrust.ui

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.text.format.DateUtils
import android.text.format.Formatter
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.apptrust.R
import com.apptrust.data.AppTrustDatabase
import com.apptrust.data.Signing
import com.apptrust.score.AppBehavior
import com.apptrust.score.ScoreBreakdown
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun AppDetailScreen(app: AppBehavior, breakdown: ScoreBreakdown, onBack: () -> Unit) {
    val context = LocalContext.current
    var history by remember { mutableStateOf<List<Int>>(emptyList()) }

    LaunchedEffect(app.packageName) {
        history = withContext(Dispatchers.IO) {
            AppTrustDatabase.get(context).dao()
                .snapshotsFor(Signing.signature(app.packageName))
                .map { it.score }
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        DetailHeader(app, breakdown, onBack)
        LazyColumn(contentPadding = PaddingValues(horizontal = 24.dp, vertical = 8.dp)) {
            item { StatStrip(app) }
            item { SectionLabel(stringResource(R.string.dt_evidence)) }
            if (app.access.isEmpty() || app.access.values.all { it.eventCount30d == 0 }) {
                item {
                    Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surface) {
                        Muted(stringResource(R.string.dt_evidence_empty), modifier = Modifier.padding(16.dp))
                    }
                }
            } else {
                items(
                    app.access.values.filter { it.eventCount30d > 0 }.sortedByDescending { it.eventCount30d }
                ) { pa ->
                    EvidenceRow(pa)
                }
            }
            item { SectionLabel(stringResource(R.string.dt_history)) }
            item {
                Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surface) {
                    Column(Modifier.fillMaxWidth().padding(16.dp)) {
                        if (history.size < 2) {
                            Muted(stringResource(R.string.dt_history_empty))
                        } else {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("${history.first()}", style = AppType.label, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(Modifier.weight(1f))
                                Text("${history.last()}", style = AppType.label, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Sparkline(history)
                        }
                    }
                }
            }
            item { SectionLabel(stringResource(R.string.dt_actions)) }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(
                        onClick = {
                            context.startActivity(
                                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${app.packageName}"))
                            )
                        },
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.weight(1f)
                    ) { Text(stringResource(R.string.dt_fix)) }
                    OutlinedButton(
                        onClick = {
                            context.startActivity(
                                Intent(Intent.ACTION_DELETE, Uri.parse("package:${app.packageName}"))
                            )
                        },
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.weight(1f)
                    ) { Text(stringResource(R.string.dt_uninstall)) }
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

@Composable
private fun DetailHeader(app: AppBehavior, breakdown: ScoreBreakdown, onBack: () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 2.dp) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.Filled.ArrowBack, contentDescription = stringResource(R.string.dt_back))
                }
                Spacer(Modifier.weight(1f))
                VerdictPill(breakdown.verdict, verdictLabel(breakdown.verdict))
            }
            Spacer(Modifier.height(16.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                ScoreRing(breakdown.score, size = 72.dp, stroke = 6.dp)
                Spacer(Modifier.width(16.dp))
                Column {
                    Text(app.appLabel, style = AppType.headline)
                    Muted(app.packageName)
                }
            }
        }
    }
}

@Composable
private fun StatStrip(app: AppBehavior) {
    val context = LocalContext.current
    val size = if (app.appSizeBytes > 0) Formatter.formatFileSize(context, app.appSizeBytes) else "—"
    val last = app.lastOpenMs?.let { DateUtils.getRelativeTimeSpanString(it).toString() }
        ?: stringResource(R.string.dt_never)

    Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surface) {
        Row(Modifier.fillMaxWidth().padding(16.dp)) {
            StatCell("${app.sessions30d}", stringResource(R.string.dt_sessions_label), Modifier.weight(1f))
            StatCell(size, stringResource(R.string.dt_size_label), Modifier.weight(1f))
            StatCell(last, stringResource(R.string.dt_last_label), Modifier.weight(1f))
        }
    }
}

@Composable
private fun StatCell(value: String, label: String, modifier: Modifier = Modifier) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = modifier) {
        Text(value, style = AppType.title, maxLines = 1)
        Muted(label, modifier = Modifier.padding(top = 2.dp))
    }
}

@Composable
private fun EvidenceRow(pa: com.apptrust.score.PermissionAccess) {
    Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(prettyOp(pa.op), style = AppType.body)
                val last = pa.lastAccessMs?.let { DateUtils.getRelativeTimeSpanString(it).toString() }
                if (last != null) Muted(stringResource(R.string.dt_last_seen, last))
            }
            Column(horizontalAlignment = Alignment.End) {
                Text("×${pa.eventCount30d}", style = AppType.title, fontWeight = FontWeight.SemiBold, color = verdictColorForScore(10))
                if (pa.backgroundCount30d > 0) {
                    Muted(stringResource(R.string.dt_bg_count, pa.backgroundCount30d))
                }
            }
        }
    }
}

private fun prettyOp(op: String): String = op
    .replace('_', ' ')
    .lowercase()
    .replaceFirstChar { it.uppercase() }
