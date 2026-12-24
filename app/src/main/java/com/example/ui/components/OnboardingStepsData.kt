package com.example.ui.components

import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.icons.AppIcons
import com.example.ui.theme.GeminiSapphire
import com.example.ui.theme.GeminiViolet
import com.example.ui.theme.SignalAmber

internal data class OnboardingFeaturePoint(
    @StringRes val titleRes: Int,
    @StringRes val descriptionRes: Int,
    val icon: ImageVector,
)

internal data class OnboardingStep(
    @StringRes val tagRes: Int,
    @StringRes val titleRes: Int,
    @StringRes val summaryRes: Int,
    @StringRes val tipRes: Int,
    val heroIcon: ImageVector,
    val accent: Color,
    val points: List<OnboardingFeaturePoint>,
)

internal fun buildOnboardingSteps(primaryAccent: Color): List<OnboardingStep> = listOf(
    OnboardingStep(
        tagRes = R.string.onboarding_step1_tag,
        titleRes = R.string.onboarding_step1_title,
        summaryRes = R.string.onboarding_step1_summary,
        tipRes = R.string.onboarding_step1_tip,
        heroIcon = AppIcons.Filled.Radar,
        accent = primaryAccent,
        points = listOf(
            OnboardingFeaturePoint(
                titleRes = R.string.onboarding_step1_p1_title,
                descriptionRes = R.string.onboarding_step1_p1_desc,
                icon = AppIcons.Filled.Schedule,
            ),
            OnboardingFeaturePoint(
                titleRes = R.string.onboarding_step1_p2_title,
                descriptionRes = R.string.onboarding_step1_p2_desc,
                icon = AppIcons.Filled.Layers,
            ),
            OnboardingFeaturePoint(
                titleRes = R.string.onboarding_step1_p3_title,
                descriptionRes = R.string.onboarding_step1_p3_desc,
                icon = AppIcons.Filled.WifiOff,
            ),
        ),
    ),
    OnboardingStep(
        tagRes = R.string.onboarding_step2_tag,
        titleRes = R.string.onboarding_step2_title,
        summaryRes = R.string.onboarding_step2_summary,
        tipRes = R.string.onboarding_step2_tip,
        heroIcon = AppIcons.Filled.SimCard,
        accent = GeminiSapphire,
        points = listOf(
            OnboardingFeaturePoint(
                titleRes = R.string.onboarding_step2_p1_title,
                descriptionRes = R.string.onboarding_step2_p1_desc,
                icon = AppIcons.Filled.Fullscreen,
            ),
            OnboardingFeaturePoint(
                titleRes = R.string.onboarding_step2_p2_title,
                descriptionRes = R.string.onboarding_step2_p2_desc,
                icon = AppIcons.Filled.Bolt,
            ),
            OnboardingFeaturePoint(
                titleRes = R.string.onboarding_step2_p3_title,
                descriptionRes = R.string.onboarding_step2_p3_desc,
                icon = AppIcons.Filled.Tune,
            ),
        ),
    ),
    OnboardingStep(
        tagRes = R.string.onboarding_step3_tag,
        titleRes = R.string.onboarding_step3_title,
        summaryRes = R.string.onboarding_step3_summary,
        tipRes = R.string.onboarding_step3_tip,
        heroIcon = AppIcons.AutoMirrored.Filled.ShowChart,
        accent = Color(0xFF0D9488),
        points = listOf(
            OnboardingFeaturePoint(
                titleRes = R.string.onboarding_step3_p1_title,
                descriptionRes = R.string.onboarding_step3_p1_desc,
                icon = AppIcons.AutoMirrored.Filled.ShowChart,
            ),
            OnboardingFeaturePoint(
                titleRes = R.string.onboarding_step3_p2_title,
                descriptionRes = R.string.onboarding_step3_p2_desc,
                icon = AppIcons.Filled.Bolt,
            ),
            OnboardingFeaturePoint(
                titleRes = R.string.onboarding_step3_p3_title,
                descriptionRes = R.string.onboarding_step3_p3_desc,
                icon = AppIcons.Filled.NotificationsActive,
            ),
        ),
    ),
    OnboardingStep(
        tagRes = R.string.onboarding_step4_tag,
        titleRes = R.string.onboarding_step4_title,
        summaryRes = R.string.onboarding_step4_summary,
        tipRes = R.string.onboarding_step4_tip,
        heroIcon = AppIcons.Filled.AutoAwesome,
        accent = SignalAmber,
        points = listOf(
            OnboardingFeaturePoint(
                titleRes = R.string.onboarding_step4_p1_title,
                descriptionRes = R.string.onboarding_step4_p1_desc,
                icon = AppIcons.Filled.AutoAwesome,
            ),
            OnboardingFeaturePoint(
                titleRes = R.string.onboarding_step4_p2_title,
                descriptionRes = R.string.onboarding_step4_p2_desc,
                icon = AppIcons.AutoMirrored.Filled.CompareArrows,
            ),
            OnboardingFeaturePoint(
                titleRes = R.string.onboarding_step4_p3_title,
                descriptionRes = R.string.onboarding_step4_p3_desc,
                icon = AppIcons.Filled.History,
            ),
        ),
    ),
    OnboardingStep(
        tagRes = R.string.onboarding_step5_tag,
        titleRes = R.string.onboarding_step5_title,
        summaryRes = R.string.onboarding_step5_summary,
        tipRes = R.string.onboarding_step5_tip,
        heroIcon = AppIcons.Filled.NotificationsActive,
        accent = GeminiViolet,
        points = listOf(
            OnboardingFeaturePoint(
                titleRes = R.string.onboarding_step5_p1_title,
                descriptionRes = R.string.onboarding_step5_p1_desc,
                icon = AppIcons.Filled.Tune,
            ),
            OnboardingFeaturePoint(
                titleRes = R.string.onboarding_step5_p2_title,
                descriptionRes = R.string.onboarding_step5_p2_desc,
                icon = AppIcons.Filled.Bedtime,
            ),
            OnboardingFeaturePoint(
                titleRes = R.string.onboarding_step5_p3_title,
                descriptionRes = R.string.onboarding_step5_p3_desc,
                icon = AppIcons.Filled.Backup,
            ),
        ),
    ),
)

@Composable
internal fun OnboardingFeatureCard(
    point: OnboardingFeaturePoint,
    accent: Color,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        border = BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outline.copy(alpha = 0.25f),
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = point.icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(18.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(point.titleRes),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = stringResource(point.descriptionRes),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
internal fun OnboardingProTipCard(
    @StringRes tipRes: Int,
    accent: Color,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = accent.copy(alpha = 0.09f),
        border = BorderStroke(
            1.dp,
            accent.copy(alpha = 0.24f),
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Icon(
                imageVector = AppIcons.Filled.Lightbulb,
                contentDescription = null,
                tint = accent,
                modifier = Modifier
                    .padding(top = 2.dp)
                    .size(18.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.onboarding_tip_label),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = accent,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = stringResource(tipRes),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}
