package com.example.squareswype.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

enum class KeyboardThemeId(
    val id: String,
    val displayName: String,
    val previewBg: Color,
    val previewKey: Color,
    val previewAccent: Color
) {
    SYSTEM(
        id = "system",
        displayName = "System Dynamic",
        previewBg = Color(0xFF1F1F28),
        previewKey = Color(0xFF2E2E3A),
        previewAccent = Color(0xFFD0BCFF)
    ),
    AMOLED(
        id = "amoled",
        displayName = "AMOLED Black",
        previewBg = Color(0xFF000000),
        previewKey = Color(0xFF15161B),
        previewAccent = Color(0xFF38BDF8)
    ),
    MIDNIGHT(
        id = "midnight",
        displayName = "Midnight Indigo",
        previewBg = Color(0xFF0F172A),
        previewKey = Color(0xFF1E293B),
        previewAccent = Color(0xFF818CF8)
    ),
    FOREST(
        id = "forest",
        displayName = "Emerald Forest",
        previewBg = Color(0xFF0B1F1A),
        previewKey = Color(0xFF16352C),
        previewAccent = Color(0xFF34D399)
    ),
    SUNSET(
        id = "sunset",
        displayName = "Warm Sunset",
        previewBg = Color(0xFF1C1412),
        previewKey = Color(0xFF2E221E),
        previewAccent = Color(0xFFFB923C)
    ),
    DAYLIGHT(
        id = "daylight",
        displayName = "Crisp Daylight",
        previewBg = Color(0xFFE7ECF2),
        previewKey = Color(0xFFFFFFFF),
        previewAccent = Color(0xFF2563EB)
    ),
    MINT_LIGHT(
        id = "mint_light",
        displayName = "Mint Light",
        previewBg = Color(0xFFE6F4EE),
        previewKey = Color(0xFFFFFFFF),
        previewAccent = Color(0xFF059669)
    ),
    WARM_SAND(
        id = "warm_sand",
        displayName = "Warm Sand",
        previewBg = Color(0xFFF3ECE4),
        previewKey = Color(0xFFFFFBF7),
        previewAccent = Color(0xFFEA580C)
    );

    companion object {
        fun fromId(id: String?): KeyboardThemeId {
            return entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: SYSTEM
        }
    }
}

data class KeyboardColorPalette(
    val background: Color,
    val gutterBackground: Color,
    val keySurface: Color,
    val funcKeySurface: Color,
    val spaceSurface: Color,
    val keyText: Color,
    val funcKeyText: Color,
    val accent: Color,
    val onAccent: Color,
    val accentContainer: Color,
    val onAccentContainer: Color,
    val trailStart: Color,
    val trailEnd: Color,
    val danger: Color,
    val onDanger: Color,
    val dangerContainer: Color,
    val onDangerContainer: Color
)

@Composable
fun keyboardPaletteFor(themeId: KeyboardThemeId): KeyboardColorPalette {
    val cs = MaterialTheme.colorScheme
    return when (themeId) {
        KeyboardThemeId.SYSTEM -> KeyboardColorPalette(
            background = cs.surfaceContainerLow,
            gutterBackground = cs.surfaceContainerLowest,
            keySurface = cs.surfaceContainerLowest,
            funcKeySurface = cs.surfaceContainerHighest,
            spaceSurface = cs.surfaceContainerHigh,
            keyText = cs.onSurface,
            funcKeyText = cs.onSurfaceVariant,
            accent = cs.primary,
            onAccent = cs.onPrimary,
            accentContainer = cs.primaryContainer,
            onAccentContainer = cs.onPrimaryContainer,
            trailStart = cs.tertiary,
            trailEnd = cs.primary,
            danger = cs.error,
            onDanger = cs.onError,
            dangerContainer = cs.errorContainer,
            onDangerContainer = cs.onErrorContainer
        )

        KeyboardThemeId.AMOLED -> KeyboardColorPalette(
            background = Color(0xFF000000),
            gutterBackground = Color(0xFF070709),
            keySurface = Color(0xFF14161B),
            funcKeySurface = Color(0xFF22252D),
            spaceSurface = Color(0xFF1B1E26),
            keyText = Color(0xFFF8FAFC),
            funcKeyText = Color(0xFF94A3B8),
            accent = Color(0xFF38BDF8),
            onAccent = Color(0xFF082F49),
            accentContainer = Color(0xFF0C4A6E),
            onAccentContainer = Color(0xFFE0F2FE),
            trailStart = Color(0xFF22D3EE),
            trailEnd = Color(0xFF38BDF8),
            danger = Color(0xFFF87171),
            onDanger = Color(0xFF450A0A),
            dangerContainer = Color(0xFF7F1D1D),
            onDangerContainer = Color(0xFFFEE2E2)
        )

        KeyboardThemeId.MIDNIGHT -> KeyboardColorPalette(
            background = Color(0xFF0F172A),
            gutterBackground = Color(0xFF0B1120),
            keySurface = Color(0xFF1E293B),
            funcKeySurface = Color(0xFF334155),
            spaceSurface = Color(0xFF263348),
            keyText = Color(0xFFF1F5F9),
            funcKeyText = Color(0xFFCBD5E1),
            accent = Color(0xFF818CF8),
            onAccent = Color(0xFF1E1B4B),
            accentContainer = Color(0xFF3730A3),
            onAccentContainer = Color(0xFFE0E7FF),
            trailStart = Color(0xFFC084FC),
            trailEnd = Color(0xFF818CF8),
            danger = Color(0xFFFB7185),
            onDanger = Color(0xFF4C0519),
            dangerContainer = Color(0xFF881337),
            onDangerContainer = Color(0xFFFFE4E6)
        )

        KeyboardThemeId.FOREST -> KeyboardColorPalette(
            background = Color(0xFF0B1F1A),
            gutterBackground = Color(0xFF071612),
            keySurface = Color(0xFF16352C),
            funcKeySurface = Color(0xFF224B3F),
            spaceSurface = Color(0xFF1C4035),
            keyText = Color(0xFFECFDF5),
            funcKeyText = Color(0xFFA7F3D0),
            accent = Color(0xFF34D399),
            onAccent = Color(0xFF064E3B),
            accentContainer = Color(0xFF065F46),
            onAccentContainer = Color(0xFFD1FAE5),
            trailStart = Color(0xFF6EE7B7),
            trailEnd = Color(0xFF10B981),
            danger = Color(0xFFFCA5A5),
            onDanger = Color(0xFF450A0A),
            dangerContainer = Color(0xFF7F1D1D),
            onDangerContainer = Color(0xFFFEE2E2)
        )

        KeyboardThemeId.SUNSET -> KeyboardColorPalette(
            background = Color(0xFF1C1412),
            gutterBackground = Color(0xFF140E0D),
            keySurface = Color(0xFF2E221E),
            funcKeySurface = Color(0xFF43322C),
            spaceSurface = Color(0xFF382924),
            keyText = Color(0xFFFFF7ED),
            funcKeyText = Color(0xFFFED7AA),
            accent = Color(0xFFFB923C),
            onAccent = Color(0xFF431407),
            accentContainer = Color(0xFF9A3412),
            onAccentContainer = Color(0xFFFFEDD5),
            trailStart = Color(0xFFF472B6),
            trailEnd = Color(0xFFFB923C),
            danger = Color(0xFFF87171),
            onDanger = Color(0xFF450A0A),
            dangerContainer = Color(0xFF7F1D1D),
            onDangerContainer = Color(0xFFFEE2E2)
        )

        KeyboardThemeId.DAYLIGHT -> KeyboardColorPalette(
            background = Color(0xFFE7ECF2),
            gutterBackground = Color(0xFFDCE3EC),
            keySurface = Color(0xFFFFFFFF),
            funcKeySurface = Color(0xFFD2DCE8),
            spaceSurface = Color(0xFFF4F7FB),
            keyText = Color(0xFF0F172A),
            funcKeyText = Color(0xFF475569),
            accent = Color(0xFF2563EB),
            onAccent = Color(0xFFFFFFFF),
            accentContainer = Color(0xFFDBEAFE),
            onAccentContainer = Color(0xFF1E3A8A),
            trailStart = Color(0xFF06B6D4),
            trailEnd = Color(0xFF2563EB),
            danger = Color(0xFFDC2626),
            onDanger = Color(0xFFFFFFFF),
            dangerContainer = Color(0xFFFEE2E2),
            onDangerContainer = Color(0xFF991B1B)
        )

        KeyboardThemeId.MINT_LIGHT -> KeyboardColorPalette(
            background = Color(0xFFE6F4EE),
            gutterBackground = Color(0xFFD7ECE3),
            keySurface = Color(0xFFFFFFFF),
            funcKeySurface = Color(0xFFCDE5DB),
            spaceSurface = Color(0xFFF3FAF7),
            keyText = Color(0xFF064E3B),
            funcKeyText = Color(0xFF2E6F5E),
            accent = Color(0xFF059669),
            onAccent = Color(0xFFFFFFFF),
            accentContainer = Color(0xFFD1FAE5),
            onAccentContainer = Color(0xFF065F46),
            trailStart = Color(0xFF14B8A6),
            trailEnd = Color(0xFF059669),
            danger = Color(0xFFDC2626),
            onDanger = Color(0xFFFFFFFF),
            dangerContainer = Color(0xFFFEE2E2),
            onDangerContainer = Color(0xFF991B1B)
        )

        KeyboardThemeId.WARM_SAND -> KeyboardColorPalette(
            background = Color(0xFFF3ECE4),
            gutterBackground = Color(0xFFE9DFD3),
            keySurface = Color(0xFFFFFBF7),
            funcKeySurface = Color(0xFFE3D5C5),
            spaceSurface = Color(0xFFFAF5EE),
            keyText = Color(0xFF292524),
            funcKeyText = Color(0xFF57534E),
            accent = Color(0xFFEA580C),
            onAccent = Color(0xFFFFFFFF),
            accentContainer = Color(0xFFFFEDD5),
            onAccentContainer = Color(0xFF9A3412),
            trailStart = Color(0xFFF59E0B),
            trailEnd = Color(0xFFEA580C),
            danger = Color(0xFFDC2626),
            onDanger = Color(0xFFFFFFFF),
            dangerContainer = Color(0xFFFEE2E2),
            onDangerContainer = Color(0xFF991B1B)
        )
    }
}
