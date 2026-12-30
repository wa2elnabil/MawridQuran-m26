
package com.mawrid.quran.ui.screens.reader

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.graphicsLayer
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
    modifier: Modifier = Modifier,
    vertical: Boolean = false
) {
    val decreaseDescription = tr(
        "Decrease Quran text size",
        "تصغير حجم خط القرآن"
    )

    val increaseDescription = tr(
        "Increase Quran text size",
        "تكبير حجم خط القرآن"
    )

    if (vertical) {
        Surface(
            modifier = modifier.width(52.dp),
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.94f),
            tonalElevation = 3.dp,
            shadowElevation = 3.dp
        ) {
            Column(
                modifier = Modifier.padding(vertical = 4.dp, horizontal = 3.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    "A+",
                    modifier = Modifier.semantics { contentDescription = increaseDescription },
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
                IconButton(
                    enabled = fontSize < MAX_READER_FONT_SIZE,
                    onClick = { onFontSizeChange((fontSize + 1f).coerceAtMost(MAX_READER_FONT_SIZE)) },
                    modifier = Modifier.height(30.dp).width(40.dp)
                ) {
                    Text("+", fontSize = 17.sp, fontWeight = FontWeight.Bold)
                }
                Box(
                    modifier = Modifier.width(42.dp).height(112.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Slider(
                        value = fontSize.coerceIn(MIN_READER_FONT_SIZE, MAX_READER_FONT_SIZE),
                        onValueChange = onFontSizeChange,
                        valueRange = MIN_READER_FONT_SIZE..MAX_READER_FONT_SIZE,
                        steps = 23,
                        modifier = Modifier.width(112.dp).height(36.dp)
                            .graphicsLayer { rotationZ = 270f }
                            .semantics { contentDescription = "Quran text size" }
                    )
                }
                IconButton(
                    enabled = fontSize > MIN_READER_FONT_SIZE,
                    onClick = { onFontSizeChange((fontSize - 1f).coerceAtLeast(MIN_READER_FONT_SIZE)) },
                    modifier = Modifier.height(30.dp).width(40.dp)
                ) {
                    Text("−", fontSize = 17.sp, fontWeight = FontWeight.Bold)
                }
                Text(
                    "${fontSize.toInt()}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    } else {
        Surface(
            modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            tonalElevation = 1.dp
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                IconButton(
                    enabled = fontSize > MIN_READER_FONT_SIZE,
                    onClick = { onFontSizeChange((fontSize - 1f).coerceAtLeast(MIN_READER_FONT_SIZE)) },
                    modifier = Modifier.semantics { contentDescription = decreaseDescription }
                ) { Text("A−", fontSize = 16.sp, fontWeight = FontWeight.SemiBold) }
                Slider(
                    value = fontSize.coerceIn(MIN_READER_FONT_SIZE, MAX_READER_FONT_SIZE),
                    onValueChange = onFontSizeChange,
                    valueRange = MIN_READER_FONT_SIZE..MAX_READER_FONT_SIZE,
                    steps = 23,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    enabled = fontSize < MAX_READER_FONT_SIZE,
                    onClick = { onFontSizeChange((fontSize + 1f).coerceAtMost(MAX_READER_FONT_SIZE)) },
                    modifier = Modifier.semantics { contentDescription = increaseDescription }
                ) { Text("A+", fontSize = 16.sp, fontWeight = FontWeight.SemiBold) }
                Text("${fontSize.toInt()} sp", style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
