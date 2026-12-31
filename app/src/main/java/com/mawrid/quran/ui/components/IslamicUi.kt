package com.mawrid.quran.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import com.mawrid.quran.ui.theme.GoldAntique
import com.mawrid.quran.ui.theme.GoldSoft
import com.mawrid.quran.ui.theme.MawridDimens
import com.mawrid.quran.ui.theme.MawridRadius


/**
 * Shared engraved Mamluk geometric ornament used throughout the interface.
 * Keep a generous minimum display size so its fine detailing remains legible.
 */
@Suppress("UNUSED_PARAMETER")
@Composable
fun MawridFloralOrnament(
    modifier: Modifier = Modifier,
    tint: Color = GoldAntique,
    alpha: Float = 0.72f
) {
    // Preserve the PNG's original bronze/gold detailing rather than flattening it with a tint.
    Image(
        painter = painterResource(com.mawrid.quran.R.drawable.mawrid_rosette),
        contentDescription = null,
        modifier = modifier.alpha(alpha),
        contentScale = ContentScale.Fit
    )
}

/** Transparent gold artwork divider used to carry the Mawrid identity across screens. */
@Composable
fun MawridArtworkDivider(
    imageRes: Int,
    modifier: Modifier = Modifier,
    height: Dp = 42.dp,
    alpha: Float = 0.82f
) {
    // The source artwork is 2:1 with generous transparent vertical padding.
    // Render at its native aspect ratio, then crop only that transparent padding.
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clipToBounds(),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(imageRes),
            contentDescription = null,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f)
                .alpha(alpha),
            contentScale = ContentScale.Fit
        )
    }
}

/** Thin gold rule used as an ornamental section break. */
@Composable
fun OrnamentalDivider(
    modifier: Modifier = Modifier,
    muted: Boolean = false
) {
    val gold = if (muted) {
        MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
    } else {
        GoldAntique.copy(alpha = 0.55f)
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Box(
            Modifier
                .weight(1f)
                .height(MawridDimens.goldRuleHeight)
                .background(
                    Brush.horizontalGradient(
                        listOf(Color.Transparent, gold)
                    )
                )
        )
        Box(
            Modifier
                .padding(horizontal = 10.dp)
                .size(6.dp)
                .clip(CircleShape)
                .background(gold)
        )
        Box(
            Modifier
                .weight(1f)
                .height(MawridDimens.goldRuleHeight)
                .background(
                    Brush.horizontalGradient(
                        listOf(gold, Color.Transparent)
                    )
                )
        )
    }
}

/** Section title with optional subtitle and gold accent bar. */
@Composable
fun MawridSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .width(MawridDimens.accentWidth)
                    .height(22.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(GoldAntique.copy(alpha = 0.85f))
            )
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            MawridFloralOrnament(
                modifier = Modifier
                    .padding(start = 8.dp)
                    .size(34.dp),
                alpha = 0.78f
            )
        }
        Spacer(Modifier.height(4.dp))
        OrnamentalDivider(muted = true)
    }
}

/**
 * Soft manuscript card for home / settings / lists.
 * Gold hairline border; surface from the active theme.
 */
@Composable
fun MawridCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(MawridRadius.card)
    val border = BorderStroke(
        MawridDimens.ornamentalStroke,
        GoldAntique.copy(alpha = 0.28f)
    )
    val colors = CardDefaults.cardColors(
        containerColor = MaterialTheme.colorScheme.surface
    )
    if (onClick != null) {
        Card(
            onClick = onClick,
            modifier = modifier.fillMaxWidth(),
            shape = shape,
            border = border,
            colors = colors,
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
            content = content
        )
    } else {
        Card(
            modifier = modifier.fillMaxWidth(),
            shape = shape,
            border = border,
            colors = colors,
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
            content = content
        )
    }
}

/** Home / hub action tile with icon disc and title. */
@Composable
fun MawridActionTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    MawridCard(modifier = modifier, onClick = onClick) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/** Soft top banner for screens (home greeting, downloads header). */
@Composable
fun MawridHeroBanner(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(MawridRadius.banner),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, GoldAntique.copy(alpha = 0.22f))
    ) {
        Box(Modifier.fillMaxWidth()) {
            MawridFloralOrnament(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 5.dp, end = 5.dp)
                    .size(76.dp),
                alpha = 0.30f
            )
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(start = 18.dp, end = 76.dp, top = 16.dp, bottom = 16.dp)
            ) {
                Text(
                    title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                )
                Spacer(Modifier.height(10.dp))
                OrnamentalDivider(muted = true)
            }
        }
    }
}

/**
 * Artwork is deliberately mounted on a warm parchment panel. This keeps the
 * opaque illustrations intentional and readable in both light and dark themes.
 * It is used only in app chrome, never in the Mushaf reading surface.
 */
@Composable
fun MawridArtworkPanel(
    imageRes: Int,
    contentDescription: String,
    modifier: Modifier = Modifier,
    height: Dp = 156.dp
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(MawridRadius.banner),
        color = Color(0xFFF3EBDD),
        border = BorderStroke(1.dp, GoldAntique.copy(alpha = 0.34f)),
        shadowElevation = 1.dp
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(height)
                .padding(8.dp),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(imageRes),
                contentDescription = contentDescription,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Fit
            )
        }
    }
}

/** List row with optional leading icon and trailing content. */
@Composable
fun MawridListRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    leading: @Composable (() -> Unit)? = null,
    trailing: @Composable (RowScope.() -> Unit)? = null,
    onClick: (() -> Unit)? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (onClick != null) Modifier.clickable(onClick = onClick)
                else Modifier
            )
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (leading != null) {
            leading()
            Spacer(Modifier.width(12.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (trailing != null) {
            Spacer(Modifier.width(8.dp))
            Row(content = trailing)
        }
    }
}

@Composable
fun MawridEmptyState(
    message: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier
            .fillMaxWidth()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        MawridFloralOrnament(
            modifier = Modifier.size(64.dp),
            alpha = 0.82f
        )
        Spacer(Modifier.height(8.dp))
        OrnamentalDivider()
        Text(
            message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        OrnamentalDivider()
    }
}

/** Subtle gold top hairline under a top app bar. */
@Composable
fun MawridTopRule(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(32.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        HorizontalDivider(
            modifier = Modifier.weight(1f),
            thickness = 1.dp,
            color = GoldSoft.copy(alpha = 0.35f)
        )
        Spacer(Modifier.width(8.dp))
        MawridFloralOrnament(
            modifier = Modifier.size(28.dp),
            alpha = 0.86f
        )
        Spacer(Modifier.width(8.dp))
        HorizontalDivider(
            modifier = Modifier.weight(1f),
            thickness = 1.dp,
            color = GoldSoft.copy(alpha = 0.35f)
        )
    }
}

/**
 * Shared application chrome for non-reader screens. A restrained gold rule
 * separates navigation from page content without changing Mushaf rendering.
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun MawridTopAppBar(
    title: @Composable () -> Unit,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        androidx.compose.material3.TopAppBar(
            title = title,
            navigationIcon = navigationIcon,
            actions = actions,
            colors = androidx.compose.material3.TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.surface
            )
        )
        MawridTopRule()
    }
}
