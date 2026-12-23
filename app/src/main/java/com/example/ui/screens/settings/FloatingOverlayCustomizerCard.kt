package com.example.ui.screens.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.CounterAccentPalette
import com.example.model.CounterProfile
import com.example.model.FloatingOverlayConfig
import com.example.model.MonitorTarget
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.util.CountFormatter
import kotlin.math.roundToInt

@Composable
fun FloatingOverlayCustomizerCard(
    config: FloatingOverlayConfig,
    counters: List<CounterProfile>,
    onConfigChange: (FloatingOverlayConfig) -> Unit,
    modifier: Modifier = Modifier,
) {
    val normalized = config.normalized()
    val redCounter = counters.firstOrNull { it.key == MonitorTarget.KEY_RED }
    val previewCount = redCounter?.stats?.lastKnownCount ?: 2450L
    val redAccent = Color(CounterAccentPalette.CRIMSON_ARGB)
    val scale = normalized.scalePercent / 100f
    val opacity = (normalized.opacityPercent / 100f).coerceIn(0.4f, 1f)
    val isModified = normalized.scalePercent != FloatingOverlayConfig.DEFAULT_SCALE_PERCENT ||
        normalized.opacityPercent != FloatingOverlayConfig.DEFAULT_OPACITY_PERCENT

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("floating_overlay_customizer_card"),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
        ),
        border = BorderStroke(
            width = 1.dp,
            color = redAccent.copy(alpha = 0.22f),
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    shape = RoundedCornerShape((22f * scale).dp),
                    color = Color(0xFF14161D),
                    border = BorderStroke((1f * scale).coerceAtLeast(1f).dp, redAccent.copy(alpha = 0.7f)),
                    tonalElevation = 4.dp,
                    modifier = Modifier
                        .alpha(opacity)
                        .testTag("floating_overlay_live_preview"),
                ) {
                    Row(
                        modifier = Modifier.padding(
                            horizontal = (12f * scale).dp,
                            vertical = (7f * scale).dp,
                        ),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy((8f * scale).dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size((9f * scale).coerceAtLeast(6f).dp)
                                .clip(CircleShape)
                                .background(Color(0xFF00E676)),
                        )
                        Text(
                            text = CountFormatter.formatCount(previewCount),
                            color = Color.White,
                            fontSize = (16f * scale).sp,
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                        )
                        Box(
                            modifier = Modifier
                                .size((26f * scale).coerceIn(20f, 34f).dp)
                                .clip(CircleShape)
                                .background(Color(0xFF2A2024)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = null,
                                tint = Color(0xFFFF8A80),
                                modifier = Modifier.size((14f * scale).coerceIn(11f, 18f).dp),
                            )
                        }
                    }
                }
            }

            SettingsSubtleDivider()

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "الحجم",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "${normalized.scalePercent}%",
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily),
                        fontWeight = FontWeight.Bold,
                        color = redAccent,
                    )
                }
                Slider(
                    value = normalized.scalePercent.toFloat(),
                    onValueChange = { raw ->
                        val next = (raw / 5f).roundToInt() * 5
                        onConfigChange(normalized.copy(scalePercent = next).normalized())
                    },
                    valueRange = FloatingOverlayConfig.MIN_SCALE_PERCENT.toFloat()..
                        FloatingOverlayConfig.MAX_SCALE_PERCENT.toFloat(),
                    colors = SliderDefaults.colors(
                        thumbColor = redAccent,
                        activeTrackColor = redAccent,
                        inactiveTrackColor = redAccent.copy(alpha = 0.2f),
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("floating_overlay_scale_slider"),
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "الشفافية",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "${normalized.opacityPercent}%",
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily),
                        fontWeight = FontWeight.Bold,
                        color = redAccent,
                    )
                }
                Slider(
                    value = normalized.opacityPercent.toFloat(),
                    onValueChange = { raw ->
                        val next = (raw / 2f).roundToInt() * 2
                        onConfigChange(normalized.copy(opacityPercent = next).normalized())
                    },
                    valueRange = FloatingOverlayConfig.MIN_OPACITY_PERCENT.toFloat()..
                        FloatingOverlayConfig.MAX_OPACITY_PERCENT.toFloat(),
                    colors = SliderDefaults.colors(
                        thumbColor = redAccent,
                        activeTrackColor = redAccent,
                        inactiveTrackColor = redAccent.copy(alpha = 0.2f),
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("floating_overlay_opacity_slider"),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "الضغط: فحص فوري • الضغط مطولاً: فتح التطبيق",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Start,
                    modifier = Modifier.weight(1f),
                )
                if (isModified) {
                    TextButton(
                        onClick = { onConfigChange(FloatingOverlayConfig.FIXED) },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("floating_overlay_reset_style_button"),
                    ) {
                        Text(
                            text = "إعادة الضبط",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }
    }
}
