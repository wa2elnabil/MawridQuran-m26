
package com.mawrid.quran.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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

    val progress by progressStore.progress.collectAsState(
        initial = null
    )

    val goal = progress?.dailyGoal
        ?: ReadingProgressStore.DEFAULT_DAILY_GOAL

    val visited = progress?.todayPagesRead ?: 0

    var sliderValue by remember {
        mutableFloatStateOf(goal.toFloat())
    }

    LaunchedEffect(goal) {
        sliderValue = goal.toFloat()
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        SectionTitle(
            tr("Daily reading goal", "هدف القراءة اليومي")
        )

        Text(
            tr(
                "Build a consistent habit with a daily page target.",
                "حافظ على عادة يومية بتحديد عدد مستهدف من الصفحات."
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor =
                    MaterialTheme.colorScheme.surfaceContainerLow
            )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        tr("Daily target", "الهدف اليومي"),
                        style = MaterialTheme.typography.titleSmall
                    )

                    Text(
                        tr("$goal pages", "$goal صفحات"),
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.titleSmall
                    )
                }

                Slider(
                    value = sliderValue,
                    onValueChange = { sliderValue = it },
                    onValueChangeFinished = {
                        scope.launch {
                            progressStore.setDailyGoal(
                                sliderValue.toInt().coerceIn(1, 100)
                            )
                        }
                    },
                    valueRange = 1f..100f,
                    steps = 98
                )

                Text(
                    tr(
                        "Today's distinct pages visited: $visited / $goal",
                        "الصفحات المختلفة التي زرتها اليوم: $visited / $goal"
                    ),
                    style = MaterialTheme.typography.bodyMedium
                )

                LinearProgressIndicator(
                    progress = {
                        progress?.todayProgress ?: 0f
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                if (progress?.todayGoalReached == true) {
                    Text(
                        tr(
                            "Daily goal reached. Excellent consistency!",
                            "لقد حققت هدف اليوم. أحسنت في المحافظة على الاستمرار!"
                        ),
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(5, 10, 20).forEach { preset ->
                        Button(
                            onClick = {
                                scope.launch {
                                    progressStore.setDailyGoal(preset)
                                }
                            },
                            enabled = goal != preset,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                tr("$preset pages", "$preset صفحات")
                            )
                        }
                    }
                }
            }
        }
    }
}
