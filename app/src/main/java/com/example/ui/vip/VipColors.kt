package com.example.ui.vip

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.example.ui.theme.LocalIsDarkTheme
import com.example.vip.AcceptanceStatus

data class VipStatusPalette(
    val content: Color,
    val container: Color,
)

object VipColors {
    val EmeraldLight = Color(0xFF1B7A4B)
    val EmeraldContainerLight = Color(0xFFD5F5E3)
    val EmeraldDark = Color(0xFF6FE3A4)
    val EmeraldContainerDark = Color(0xFF0E3D25)

    val DualGoldLight = Color(0xFF9E6B00)
    val DualGoldContainerLight = Color(0xFFFFF0C2)
    val DualGoldDark = Color(0xFFF7BE48)
    val DualGoldContainerDark = Color(0xFF4A3200)

    val PatternIndigoLight = Color(0xFF2E4D9E)
    val PatternIndigoContainerLight = Color(0xFFDCE4FF)
    val PatternIndigoDark = Color(0xFFAEC6FF)
    val PatternIndigoContainerDark = Color(0xFF1C2D5A)

    val StarGoldLight = Color(0xFFB37400)
    val StarGoldDark = Color(0xFFFFB300)

    val AnatomyPrefixLight = Color(0xFF1557B0)
    val AnatomyPrefixDark = Color(0xFF7CB2FF)
    val AnatomyGoldLight = Color(0xFF9C6400)
    val AnatomyGoldDark = Color(0xFFFFCA45)
    val AnatomyVioletLight = Color(0xFF6200EA)
    val AnatomyVioletDark = Color(0xFFC49BFF)
    val AnatomyEmeraldLight = Color(0xFF147244)
    val AnatomyEmeraldDark = Color(0xFF6FE3A4)
    val AnatomyCyanLight = Color(0xFF007680)
    val AnatomyCyanDark = Color(0xFF5CE1E6)
    val AnatomyStepAccentLight = Color(0xFFC2410C)
    val AnatomyStepAccentDark = Color(0xFFFF8F5C)

    val GeminiSapphire = Color(0xFF1A73E8)
    val GeminiViolet = Color(0xFF7C4DFF)

    @Composable
    fun starGold(darkTheme: Boolean = LocalIsDarkTheme.current): Color =
        if (darkTheme) StarGoldDark else StarGoldLight

    @Composable
    fun statusPalette(status: AcceptanceStatus, darkTheme: Boolean = LocalIsDarkTheme.current): VipStatusPalette {
        return when (status) {
            AcceptanceStatus.ACCEPTED_REFERENCE_ONLY -> if (darkTheme) {
                VipStatusPalette(EmeraldDark, EmeraldContainerDark)
            } else {
                VipStatusPalette(EmeraldLight, EmeraldContainerLight)
            }
            AcceptanceStatus.ACCEPTED_DUAL -> if (darkTheme) {
                VipStatusPalette(DualGoldDark, DualGoldContainerDark)
            } else {
                VipStatusPalette(DualGoldLight, DualGoldContainerLight)
            }
            AcceptanceStatus.ACCEPTED_PATTERN_ONLY -> if (darkTheme) {
                VipStatusPalette(PatternIndigoDark, PatternIndigoContainerDark)
            } else {
                VipStatusPalette(PatternIndigoLight, PatternIndigoContainerLight)
            }
            AcceptanceStatus.REJECTED -> VipStatusPalette(
                content = MaterialTheme.colorScheme.error,
                container = MaterialTheme.colorScheme.errorContainer,
            )
        }
    }
}
