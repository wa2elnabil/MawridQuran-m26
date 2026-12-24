
package com.mawrid.quran.ui.screens.reader

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.weight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mawrid.quran.ui.components.tr

private const val MIN_READER_FONT_SIZE = 20f
private const val MAX_READER_FONT_SIZE = 44f

@Composable
internal fun ReaderFontSizeControl(
    fontSize: Float,
    onFontSizeChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        tonalElevation = 1.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            IconButton(
                enabled = fontSize > MIN_READER_FONT_SIZE,
                onClick = {
                    onFontSizeChange(
                        (fontSize - 1f).coerceAtLeast(MIN_READER_FONT_SIZE)
                    )
                },
                modifier = Modifier.semantics {
                    contentDescription = tr(
                        "Decrease Quran text size",
                        "تصغير حجم خط القرآن"
                    )
                }
            ) {
                Text(
                    "A−",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Slider(
                value = fontSize.coerceIn(
                    MIN_READER_FONT_SIZE,
                    MAX_READER_FONT_SIZE
                ),
                onValueChange = onFontSizeChange,
                valueRange = MIN_READER_FONT_SIZE..MAX_READER_FONT_SIZE,
                steps = 23,
                modifier = Modifier.weight(1f)
            )

            IconButton(
                enabled = fontSize < MAX_READER_FONT_SIZE,
                onClick = {
                    onFontSizeChange(
                        (fontSize + 1f).coerceAtMost(MAX_READER_FONT_SIZE)
                    )
                },
                modifier = Modifier.semantics {
                    contentDescription = tr(
                        "Increase Quran text size",
                        "تكبير حجم خط القرآن"
                    )
                }
            ) {
                Text(
                    "A+",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Text(
                "${fontSize.toInt()} sp",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
