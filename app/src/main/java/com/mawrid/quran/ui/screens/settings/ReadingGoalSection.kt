package com.mawrid.quran.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mawrid.quran.data.prefs.ReadingProgressStore
import com.mawrid.quran.ui.components.tr
import kotlinx.coroutines.launch

@Composable
internal fun ReadingGoalSection(
    progressStore: ReadingProgressStore
) {
    val scope = rememberCoroutineScope()
    val progress by progressStore.progress.collectAsState(initial = null)
    val goal = progress?.dailyGoal ?: ReadingProgressStore.DEFAULT_DAILY_GOAL
    val visited = progress?.todayPagesRead ?: 0
    var sliderValue by remember { mutableFloatStateOf(goal.toFloat()) }

    LaunchedEffect(goal) {
        sliderValue = goal.toFloat()
    }

    SettingsGroup(
        title = tr("Daily reading goal", "هدف القراءة اليومي"),
        subtitle = tr(
            "Counts distinct mushaf pages you open today.",
            "يحسب صفحات المصحف المختلفة التي تفتحها اليوم."
        )
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                tr("Pages per day", "صفحات في اليوم"),
                style = MaterialTheme.typography.bodyMedium
            )
            Text(
                goal.toString(),
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.titleMedium
            )
        }

        Slider(
            value = sliderValue,
            onValueChange = { sliderValue = it },
            onValueChangeFinished = {
                scope.launch {
                    progressStore.setDailyGoal(sliderValue.toInt().coerceIn(1, 100))
                }
            },
            valueRange = 1f..100f,
            steps = 98
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(5, 10, 20, 40).forEach { preset ->
                FilterChip(
                    selected = goal == preset,
                    onClick = {
                        scope.launch { progressStore.setDailyGoal(preset) }
                    },
                    label = { Text("$preset") }
                )
            }
        }

        Text(
            tr(
                "Today: $visited / $goal pages",
                "اليوم: $visited / $goal صفحة"
            ),
            style = MaterialTheme.typography.bodyMedium
        )

        LinearProgressIndicator(
            progress = { progress?.todayProgress ?: 0f },
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp)
        )

        if (progress?.todayGoalReached == true) {
            Text(
                tr(
                    "Daily goal reached. Excellent consistency!",
                    "لقد حققت هدف اليوم. أحسنت!"
                ),
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(top = 8.dp)
            )
        }
    }
}
