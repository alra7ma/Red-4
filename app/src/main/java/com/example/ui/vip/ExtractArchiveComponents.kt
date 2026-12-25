package com.example.ui.vip

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.icons.AppIcons
import com.example.ui.theme.GeminiSapphire
import com.example.ui.theme.GeminiViolet
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalEmerald
import com.example.vip.VipExtractionHealth

@Composable
internal fun ExtractionHealthStrip(
    health: VipExtractionHealth,
    modifier: Modifier = Modifier,
) {
    val accent = when (health.level) {
        VipExtractionHealth.HealthLevel.GOOD -> SignalEmerald
        VipExtractionHealth.HealthLevel.ACTIVE -> GeminiSapphire
        VipExtractionHealth.HealthLevel.WARN -> SignalAmber
        VipExtractionHealth.HealthLevel.PAUSED -> SignalAmber
        VipExtractionHealth.HealthLevel.IDLE -> Color(0xFFB8C0D4)
    }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = 0.06f))
            .padding(horizontal = 10.dp, vertical = 8.dp)
            .testTag("vip_extraction_health_strip"),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(accent),
                )
                Text(
                    text = "صحة الاستخراج",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.85f),
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Surface(
                shape = CircleShape,
                color = accent.copy(alpha = 0.20f),
            ) {
                Text(
                    text = health.label,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum",
                    ),
                    color = accent,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(5.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.12f)),
        ) {
            if (health.completionFraction > 0f) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(health.completionFraction)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(accent),
                )
            }
        }
        Text(
            text = health.detail,
            style = MaterialTheme.typography.labelSmall,
            color = Color(0xFFB8C0D4),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun CheckpointResumeBanner(
    detectedCount: Int,
    onResume: () -> Unit,
    onDiscard: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("vip_resume_checkpoint_banner"),
        shape = RoundedCornerShape(12.dp),
        color = SignalAmber.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, SignalAmber.copy(alpha = 0.55f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Filled.PlayArrow,
                contentDescription = null,
                tint = SignalAmber,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = "توجد جولة غير مكتملة ($detectedCount رقم)",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = Color.White,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            TextButton(
                onClick = onDiscard,
                modifier = Modifier.testTag("vip_discard_checkpoint_button"),
            ) {
                Text("تجاهل", color = Color(0xFFB8C0D4))
            }
            Surface(
                onClick = onResume,
                shape = RoundedCornerShape(8.dp),
                color = SignalAmber,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("vip_resume_checkpoint_button"),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(horizontal = 12.dp),
                ) {
                    Text(
                        text = "استئناف",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF1A1404),
                    )
                }
            }
        }
    }
}

@Composable
internal fun CompareModeBanner(
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("vip_compare_mode_bar"),
        shape = MaterialTheme.shapes.small,
        color = GeminiViolet.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, GeminiViolet.copy(alpha = 0.55f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = AppIcons.AutoMirrored.Filled.CompareArrows,
                contentDescription = null,
                tint = GeminiViolet,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = "اختر جولة ثانية للمقارنة المباشرة",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            TextButton(
                onClick = onCancel,
                modifier = Modifier.testTag("vip_compare_cancel_button"),
            ) {
                Text("إلغاء")
            }
        }
    }
}

@Composable
internal fun AcceptedTrendSparkline(
    values: List<Int>,
    lineColor: Color,
    modifier: Modifier = Modifier,
) {
    if (values.size < 2) return
    val minVal = remember(values) { values.minOrNull() ?: 0 }
    val maxVal = remember(values) { values.maxOrNull() ?: 1 }
    val span = (maxVal - minVal).coerceAtLeast(1)

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(34.dp)
            .testTag("vip_archive_totals_sparkline"),
    ) {
        val w = size.width
        val h = size.height
        val padY = 4.dp.toPx()
        val usableH = (h - padY * 2f).coerceAtLeast(1f)
        val stepX = w / (values.size - 1).coerceAtLeast(1)

        val linePath = Path()
        val fillPath = Path()
        var lastX = 0f
        var lastY = h - padY
        values.forEachIndexed { i, v ->
            val x = i * stepX
            val norm = (v - minVal).toFloat() / span.toFloat()
            val y = padY + usableH * (1f - norm)
            if (i == 0) {
                linePath.moveTo(x, y)
                fillPath.moveTo(x, h)
                fillPath.lineTo(x, y)
            } else {
                linePath.lineTo(x, y)
                fillPath.lineTo(x, y)
            }
            lastX = x
            lastY = y
        }
        fillPath.lineTo(lastX, h)
        fillPath.close()

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(lineColor.copy(alpha = 0.28f), Color.Transparent),
            ),
        )
        drawPath(
            path = linePath,
            color = lineColor,
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
        drawCircle(color = lineColor, radius = 3.2.dp.toPx(), center = Offset(lastX, lastY))
    }
}

@Composable
internal fun WeeklyArchiveSectionHeader(
    title: String,
    runCount: Int,
    expanded: Boolean,
    onToggle: () -> Unit,
    testTag: String,
) {
    Surface(
        onClick = onToggle,
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag(testTag),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = AppIcons.Filled.Schedule,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
            ) {
                Text(
                    text = "$runCount",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum",
                    ),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                )
            }
            Icon(
                imageVector = if (expanded) AppIcons.Filled.ExpandLess else AppIcons.Filled.ExpandMore,
                contentDescription = if (expanded) "طي الأسبوع" else "توسيع الأسبوع",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}
