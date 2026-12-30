package com.mawrid.quran.ui.screens.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mawrid.quran.ui.components.tr
import kotlin.math.roundToInt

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
    val sliderDescription = tr(
        "Quran text size",
        "حجم خط القرآن"
    )

    val value = fontSize.coerceIn(MIN_READER_FONT_SIZE, MAX_READER_FONT_SIZE)
    val range = MAX_READER_FONT_SIZE - MIN_READER_FONT_SIZE
    val currentOnFontSizeChange = rememberUpdatedState(onFontSizeChange)

    if (vertical) {
        // Tall side strip: large +/- and a real vertical drag track (not a
        // rotated Slider — those keep a tiny hit target after rotation).
        Surface(
            modifier = modifier.width(48.dp),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.96f),
            tonalElevation = 4.dp,
            shadowElevation = 4.dp
        ) {
            Column(
                modifier = Modifier
                    .padding(vertical = 8.dp, horizontal = 4.dp)
                    .semantics { contentDescription = sliderDescription },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    "A+",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
                IconButton(
                    enabled = value < MAX_READER_FONT_SIZE,
                    onClick = {
                        onFontSizeChange((value + 1f).coerceAtMost(MAX_READER_FONT_SIZE))
                    },
                    modifier = Modifier.size(48.dp)
                ) {
                    Text("+", fontSize = 22.sp, fontWeight = FontWeight.Bold)
                }

                // ~240dp tall drag region
                val trackH = 240.dp
                Box(
                    modifier = Modifier
                        .width(32.dp)
                        .height(trackH)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)
                        )
                        .pointerInput(Unit) {
                            detectVerticalDragGestures { change, _ ->
                                change.consume()
                                val y = change.position.y.coerceIn(0f, size.height.toFloat())
                                // Top = larger size (A+), bottom = smaller
                                val t = 1f - (y / size.height.toFloat())
                                val next = (MIN_READER_FONT_SIZE + t * range)
                                    .roundToInt()
                                    .toFloat()
                                    .coerceIn(MIN_READER_FONT_SIZE, MAX_READER_FONT_SIZE)
                                currentOnFontSizeChange.value(next)
                            }
                        },
                    contentAlignment = Alignment.TopCenter
                ) {
                    val frac = ((value - MIN_READER_FONT_SIZE) / range).coerceIn(0f, 1f)
                    // Fill from bottom up so higher size sits higher on the track
                    Box(
                        Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .fillMaxHeight(frac)
                            .background(
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                            )
                    )
                    Box(
                        Modifier
                            .offset(
                                y = (trackH - 16.dp)
                                    .coerceAtLeast(0.dp) * (1f - frac)
                            )
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary)
                    )
                }

                IconButton(
                    enabled = value > MIN_READER_FONT_SIZE,
                    onClick = {
                        onFontSizeChange((value - 1f).coerceAtLeast(MIN_READER_FONT_SIZE))
                    },
                    modifier = Modifier.size(48.dp)
                ) {
                    Text("−", fontSize = 22.sp, fontWeight = FontWeight.Bold)
                }
                Text(
                    "${value.toInt()}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    "A−",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.semantics {
                        contentDescription = decreaseDescription
                    }
                )
            }
        }
    } else {
        Surface(
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            tonalElevation = 1.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                IconButton(
                    enabled = value > MIN_READER_FONT_SIZE,
                    onClick = {
                        onFontSizeChange((value - 1f).coerceAtLeast(MIN_READER_FONT_SIZE))
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .semantics { contentDescription = decreaseDescription }
                ) {
                    Text("A−", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                }
                Slider(
                    value = value,
                    onValueChange = onFontSizeChange,
                    valueRange = MIN_READER_FONT_SIZE..MAX_READER_FONT_SIZE,
                    steps = 23,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .semantics { contentDescription = sliderDescription }
                )
                IconButton(
                    enabled = value < MAX_READER_FONT_SIZE,
                    onClick = {
                        onFontSizeChange((value + 1f).coerceAtMost(MAX_READER_FONT_SIZE))
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .semantics { contentDescription = increaseDescription }
                ) {
                    Text("A+", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}
