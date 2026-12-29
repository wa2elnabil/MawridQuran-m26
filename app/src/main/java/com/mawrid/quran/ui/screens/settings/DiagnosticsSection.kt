package com.mawrid.quran.ui.screens.settings

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.mawrid.quran.diagnostics.DiagnosticsLog
import com.mawrid.quran.ui.components.tr

@Composable
internal fun DiagnosticsSection() {
    val context = LocalContext.current
    val exportChooserTitle = tr("Export diagnostics", "تصدير التشخيص")
    var entries by remember { mutableStateOf(emptyList<String>()) }
    LaunchedEffect(Unit) { entries = DiagnosticsLog.recentEntries(context, 60) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SettingsGroup(
            title = tr("Diagnostics & troubleshooting", "التشخيص واستكشاف الأخطاء"),
            subtitle = tr("Private app logs stay on this device until you choose to export them.", "تظل سجلات التطبيق خاصة على هذا الجهاز حتى تختار تصديرها.")
        ) {
            Text(
                tr(
                    "The report includes app version, Android/device details, startup and integrity events, performance timings, and recent errors. It does not include account identifiers or Quran text.",
                    "يتضمن التقرير إصدار التطبيق ومعلومات الجهاز وأحداث بدء التشغيل وسلامة البيانات وقياسات الأداء والأخطاء الأخيرة. ولا يتضمن معرّفات الحساب أو نص القرآن."
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = {
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, "Mawrid Quran diagnostic report")
                        putExtra(Intent.EXTRA_TEXT, DiagnosticsLog.exportReport(context))
                    }
                    context.startActivity(Intent.createChooser(intent, exportChooserTitle))
                }) { Text(tr("Export report", "تصدير التقرير")) }
                OutlinedButton(onClick = {
                    DiagnosticsLog.clear(context)
                    entries = DiagnosticsLog.recentEntries(context, 60)
                }) { Text(tr("Clear logs", "مسح السجلات")) }
            }
        }
        SettingsGroup(
            title = tr("Recent events", "الأحداث الأخيرة"),
            subtitle = tr("Newest entries appear at the bottom.", "تظهر أحدث الأحداث في الأسفل.")
        ) {
            if (entries.isEmpty()) {
                Text(tr("No events recorded yet.", "لا توجد أحداث مسجلة حتى الآن."), style = MaterialTheme.typography.bodySmall)
            } else {
                Column(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    entries.forEach { line ->
                        Text(
                            line,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 3.dp)
                        )
                    }
                }
            }
            OutlinedButton(onClick = { entries = DiagnosticsLog.recentEntries(context, 60) }) {
                Text(tr("Refresh", "تحديث"))
            }
        }
    }
}
