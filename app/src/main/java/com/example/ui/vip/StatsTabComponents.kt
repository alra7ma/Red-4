package com.example.ui.vip

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.icons.AppIcons
import com.example.ui.theme.GeminiCosmicDark
import com.example.ui.theme.GeminiSapphire
import com.example.ui.theme.GeminiViolet
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.LocalOledProMode
import com.example.ui.theme.OledPureBlack
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalEmerald
import com.example.util.CountFormatter
import com.example.vip.StatRow20
import kotlin.math.roundToInt

private val StatsHeroLightContainer = Color(0xFF161E31)
private val StatsHeroLightTail = Color(0xFF1E2942)

internal data class DistributionSegment(
    val label: String,
    val count: Int,
    val color: Color,
)

@Composable
internal fun StatsSummaryHeroCard(
    totalUnique: Int,
    acceptedCount: Int,
    rejectedCount: Int,
    chainsCount: Int,
    pairsCount: Int,
    modifier: Modifier = Modifier,
) {
    val isDarkTheme = LocalIsDarkTheme.current
    val isOledMode = LocalOledProMode.current
    val containerColor = when {
        isOledMode -> OledPureBlack
        isDarkTheme -> GeminiCosmicDark
        else -> StatsHeroLightContainer
    }
    val tailColor = when {
        isOledMode -> OledPureBlack
        isDarkTheme -> GeminiCosmicDark.copy(alpha = 0.94f)
        else -> StatsHeroLightTail
    }
    val borderBrush = remember(isDarkTheme, isOledMode) {
        Brush.linearGradient(
            colors = listOf(
                GeminiSapphire.copy(alpha = if (isOledMode) 0.72f else 0.52f),
                GeminiViolet.copy(alpha = if (isOledMode) 0.62f else 0.44f),
            ),
        )
    }
    val acceptRatio = if (totalUnique > 0) (acceptedCount.toFloat() / totalUnique.toFloat()).coerceIn(0f, 1f) else 0f
    val acceptPercent = (acceptRatio * 100f).roundToInt()
    val familyTotal = chainsCount + pairsCount

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("stats_summary_hero_card"),
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = BorderStroke(1.dp, borderBrush),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .drawWithCache {
                    val bgBrush = Brush.linearGradient(
                        colors = listOf(
                            GeminiSapphire.copy(alpha = 0.24f),
                            GeminiViolet.copy(alpha = 0.14f),
                            tailColor,
                        ),
                    )
                    val glowCenter = Offset(size.width * 0.85f, size.height * 0.12f)
                    val glowRadius = (size.width * 0.55f).coerceAtLeast(1f)
                    val glowBrush = Brush.radialGradient(
                        colors = listOf(SignalEmerald.copy(alpha = 0.16f), Color.Transparent),
                        center = glowCenter,
                        radius = glowRadius,
                    )
                    onDrawBehind {
                        drawRect(brush = bgBrush)
                        drawCircle(brush = glowBrush, center = glowCenter, radius = glowRadius)
                    }
                },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = AppIcons.Filled.Analytics,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = "ملخص التحليل",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                        )
                    }
                    Surface(
                        shape = CircleShape,
                        color = SignalEmerald.copy(alpha = 0.22f),
                    ) {
                        Text(
                            text = "قبول $acceptPercent%",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum",
                            ),
                            color = SignalEmerald,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }

                // Proportion bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.12f)),
                ) {
                    if (acceptRatio > 0f) {
                        Box(
                            modifier = Modifier
                                .weight(acceptRatio)
                                .fillMaxHeight()
                                .background(SignalEmerald),
                        )
                    }
                    val rejectWeight = (1f - acceptRatio).coerceAtLeast(0f)
                    if (rejectWeight > 0f && rejectedCount > 0) {
                        Box(
                            modifier = Modifier
                                .weight(rejectWeight)
                                .fillMaxHeight()
                                .background(SignalAmber.copy(alpha = 0.72f)),
                        )
                    }
                }

                // 4 KPI mini-tiles
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    HeroKpiTile(
                        label = "الإجمالي",
                        value = CountFormatter.formatCount(totalUnique.toLong()),
                        valueColor = Color.White,
                        modifier = Modifier.weight(1f),
                    )
                    HeroKpiTile(
                        label = "مقبول",
                        value = CountFormatter.formatCount(acceptedCount.toLong()),
                        valueColor = SignalEmerald,
                        modifier = Modifier.weight(1f),
                    )
                    HeroKpiTile(
                        label = "مرفوض",
                        value = CountFormatter.formatCount(rejectedCount.toLong()),
                        valueColor = SignalAmber,
                        modifier = Modifier.weight(1f),
                    )
                    HeroKpiTile(
                        label = "العائلات",
                        value = CountFormatter.formatCount(familyTotal.toLong()),
                        valueColor = GeminiViolet,
                        modifier = Modifier.weight(1f),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color.White.copy(alpha = 0.08f),
                    ) {
                        Text(
                            text = "سلاسل: ${CountFormatter.formatCount(chainsCount.toLong())}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFamily,
                                fontFeatureSettings = "tnum",
                            ),
                            color = Color.White.copy(alpha = 0.88f),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color.White.copy(alpha = 0.08f),
                    ) {
                        Text(
                            text = "أزواج: ${CountFormatter.formatCount(pairsCount.toLong())}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFamily,
                                fontFeatureSettings = "tnum",
                            ),
                            color = Color.White.copy(alpha = 0.88f),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroKpiTile(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = Color.White.copy(alpha = 0.07f),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum",
                ),
                color = valueColor,
                maxLines = 1,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.72f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
internal fun StatsSectionHeader(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accentColor: Color,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = accentColor.copy(alpha = 0.14f),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier
                    .padding(6.dp)
                    .size(16.dp),
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
internal fun StatsDistributionCard(
    title: String,
    segments: List<DistributionSegment>,
) {
    val total = segments.sumOf { it.count }.coerceAtLeast(1)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
            ) {
                segments.filter { it.count > 0 }.forEach { seg ->
                    Box(
                        modifier = Modifier
                            .weight(seg.count.toFloat() / total.toFloat())
                            .fillMaxHeight()
                            .background(seg.color),
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                segments.forEach { seg ->
                    val pct = if (segments.sumOf { it.count } > 0) {
                        ((seg.count * 100f) / total.toFloat()).roundToInt()
                    } else 0
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(seg.color),
                        )
                        Text(
                            text = "${seg.label} ($pct%)",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFeatureSettings = "tnum",
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun StatsMetricRowCard(
    row: StatRow20,
    displayLabel: String,
    accentColor: Color,
    denominator: Int,
    isClickable: Boolean,
    onClick: () -> Unit,
) {
    val safeDenom = denominator.coerceAtLeast(1)
    val ratio = (row.count.toFloat() / safeDenom.toFloat()).coerceIn(0f, 1f)
    val pct = (ratio * 100f).roundToInt()
    val hasData = row.count > 0

    Surface(
        onClick = onClick,
        enabled = isClickable,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = 1.dp,
            color = if (hasData) accentColor.copy(alpha = 0.28f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
        ),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .alpha(if (hasData) 1f else 0.62f)
            .testTag("stats_row_${row.index}"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .width(4.dp)
                        .height(26.dp)
                        .clip(CircleShape)
                        .background(if (hasData) accentColor else MaterialTheme.colorScheme.outlineVariant),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = displayLabel,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (hasData) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (row.note.isNotBlank()) {
                        Text(
                            text = row.note,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (hasData) {
                    Text(
                        text = "$pct%",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFamily,
                            fontFeatureSettings = "tnum",
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (hasData) accentColor.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant,
                ) {
                    Text(
                        text = CountFormatter.formatCount(row.count.toLong()),
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum",
                        ),
                        color = if (hasData) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
            ) {
                if (ratio > 0f) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(ratio)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .background(accentColor.copy(alpha = 0.85f)),
                    )
                }
            }
        }
    }
}

@Composable
internal fun StatsFamilyStepPairCard(
    stepLabel: String,
    chainRow: StatRow20,
    pairRow: StatRow20,
    chainClickable: Boolean,
    pairClickable: Boolean,
    onChainClick: () -> Unit,
    onPairClick: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(horizontal = 2.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = GeminiViolet.copy(alpha = 0.14f),
            ) {
                Text(
                    text = "فارق +$stepLabel",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum",
                    ),
                    color = GeminiViolet,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                )
            }
            Spacer(
                modifier = Modifier
                    .weight(1f)
                    .height(1.dp)
                    .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            StatsFamilyCompactTile(
                row = chainRow,
                title = "سلاسل",
                accentColor = GeminiViolet,
                isClickable = chainClickable,
                onClick = onChainClick,
                modifier = Modifier.weight(1f),
            )
            StatsFamilyCompactTile(
                row = pairRow,
                title = "أزواج",
                accentColor = GeminiSapphire,
                isClickable = pairClickable,
                onClick = onPairClick,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun StatsFamilyCompactTile(
    row: StatRow20,
    title: String,
    accentColor: Color,
    isClickable: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val hasData = row.count > 0
    Surface(
        onClick = onClick,
        enabled = isClickable,
        shape = MaterialTheme.shapes.medium,
        color = if (hasData) accentColor.copy(alpha = 0.08f) else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = 1.dp,
            color = if (hasData) accentColor.copy(alpha = 0.36f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
        ),
        modifier = modifier
            .heightIn(min = 68.dp)
            .alpha(if (hasData) 1f else 0.62f)
            .testTag("stats_row_${row.index}"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = if (hasData) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = CountFormatter.formatCount(row.count.toLong()),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum",
                    ),
                    color = if (hasData) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = row.note,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
