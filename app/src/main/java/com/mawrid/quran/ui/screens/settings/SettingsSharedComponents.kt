package com.mawrid.quran.ui.screens.settings

import androidx.compose.ui.text.font.FontWeight

import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.TextButton
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.work.WorkManager
import com.mawrid.quran.ui.components.tr
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mawrid.quran.ui.theme.MawridDimens
import androidx.work.WorkInfo
import com.mawrid.quran.data.resources.ResourceDownloadWorker

@Composable
internal fun SettingsSwitch(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            title,
            modifier = Modifier.weight(1f)
        )

        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}

@Composable
internal fun TextButtonRow(
    text: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text,
            color = MaterialTheme.colorScheme.primary,
            style = MaterialTheme.typography.labelLarge
        )
    }
}

internal fun isRunning(info: WorkInfo?): Boolean {
    return info != null && (
        info.state == WorkInfo.State.RUNNING ||
            info.state == WorkInfo.State.ENQUEUED ||
            info.state == WorkInfo.State.BLOCKED
        )
}

@Composable
internal fun WorkProgress(info: WorkInfo?) {
    if (info == null || !isRunning(info)) {
        return
    }

    val done = info.progress.getInt(
        ResourceDownloadWorker.KEY_DONE,
        0
    )

    val total = info.progress.getInt(
        ResourceDownloadWorker.KEY_TOTAL,
        0
    )

    if (total > 0) {
        LinearProgressIndicator(
            progress = {
                done.toFloat() / total
            },
            modifier = Modifier.fillMaxWidth()
        )
    } else {
        LinearProgressIndicator(
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
internal fun SectionTitle(text: String) {
    Text(
        text = text,
        modifier = Modifier.padding(
            top = 12.dp,
            bottom = 6.dp
        ),
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.primary
    )
}

@Composable
internal fun Gap() {
    Spacer(
        modifier = Modifier.height(10.dp)
    )

    HorizontalDivider()

    Spacer(
        modifier = Modifier.height(6.dp)
    )
}

@Composable
internal fun SettingsHubCard(
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = MawridDimens.rowGap)
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        shape = RoundedCornerShape(MawridDimens.cardRadius)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(5.dp)
                    .height(64.dp)
                    .background(
                        MaterialTheme.colorScheme.primary,
                        RoundedCornerShape(topStart = MawridDimens.cardRadius, bottomStart = MawridDimens.cardRadius)
                    )
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 14.dp, vertical = 14.dp)
            ) {
                Text(
                    title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(MawridDimens.tightGap))
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(end = 12.dp)
            )
        }
    }
}


/**
 * One catalogue row: select, favourite, per-edition download with live WorkManager progress.
 */
@Composable
internal fun StudyEditionRow(
    title: String,
    subtitle: String,
    selected: Boolean,
    favorite: Boolean,
    downloadedSurahs: Int,
    uniqueWorkName: String,
    onSelect: () -> Unit,
    onToggleFavorite: () -> Unit,
    onDownload: () -> Unit,
    onDelete: () -> Unit,
    onCancel: (() -> Unit)? = null
) {
    val ctx = LocalContext.current
    val wm = remember(ctx) { WorkManager.getInstance(ctx) }
    val workInfos by wm.getWorkInfosForUniqueWorkFlow(uniqueWorkName)
        .collectAsState(initial = emptyList())
    val info = workInfos.firstOrNull()
    val running = isRunning(info)
    val done = info?.progress?.getInt(ResourceDownloadWorker.KEY_DONE, 0) ?: 0
    val total = info?.progress?.getInt(ResourceDownloadWorker.KEY_TOTAL, 114) ?: 114
    val complete = downloadedSurahs >= 114

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RadioButton(selected = selected, onClick = onSelect)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClick = onSelect)
                    .padding(vertical = 4.dp)
            ) {
                Text(title, style = MaterialTheme.typography.bodyMedium)
                if (subtitle.isNotBlank()) {
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    when {
                        complete -> tr("Downloaded · 114/114", "منزّل · ١١٤/١١٤")
                        downloadedSurahs > 0 -> tr(
                            "Partial · $downloadedSurahs/114",
                            "جزئي · $downloadedSurahs/١١٤"
                        )
                        else -> tr("Not downloaded", "غير منزّل")
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (complete) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                if (favorite) "★" else "☆",
                modifier = Modifier
                    .clickable(onClick = onToggleFavorite)
                    .padding(8.dp),
                color = if (favorite) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (running) {
            val fraction = if (total > 0) (done.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0f
            LinearProgressIndicator(
                progress = fraction,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 48.dp, end = 8.dp, bottom = 4.dp)
            )
            Text(
                tr("Downloading $done / $total", "جاري التنزيل $done / $total"),
                modifier = Modifier.padding(start = 48.dp, bottom = 4.dp),
                style = MaterialTheme.typography.labelSmall
            )
        }

        Row(
            modifier = Modifier.padding(start = 48.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (running && onCancel != null) {
                OutlinedButton(onClick = onCancel) {
                    Text(tr("Cancel", "إلغاء"))
                }
            } else {
                Button(
                    onClick = onDownload,
                    enabled = !running && !complete
                ) {
                    Text(
                        if (downloadedSurahs > 0 && !complete) tr("Resume", "استئناف")
                        else tr("Download", "تنزيل")
                    )
                }
            }
            if (downloadedSurahs > 0) {
                OutlinedButton(
                    onClick = onDelete,
                    enabled = !running
                ) {
                    Text(tr("Delete", "حذف"))
                }
            }
        }
        HorizontalDivider(modifier = Modifier.padding(top = 8.dp))
    }
}
