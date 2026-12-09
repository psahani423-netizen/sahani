package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

enum class WorkspaceThemeMode {
    INTERIOR,
    PARLOUR,
    CUSTOM
}

private val InteriorLightScheme = lightColorScheme(
    primary = EmeraldPrimary,
    onPrimary = EmeraldOnPrimary,
    primaryContainer = EmeraldContainer,
    onPrimaryContainer = EmeraldOnContainer,
    secondary = BrassSecondary,
    onSecondary = BrassOnSecondary,
    secondaryContainer = BrassContainer,
    onSecondaryContainer = BrassOnContainer,
    tertiary = TealTertiary,
    onTertiary = Color.White,
    tertiaryContainer = TealContainer,
    onTertiaryContainer = EmeraldOnContainer,
    background = IvoryBackground,
    onBackground = InkPrimary,
    surface = WarmPaperSurface,
    onSurface = InkPrimary,
    surfaceVariant = StoneSurfaceVariant,
    onSurfaceVariant = InkSecondary,
    outline = HairlineBorder,
    outlineVariant = HairlineBorder,
    error = ExpenseCrimson,
    onError = Color.White,
    errorContainer = ExpenseCrimsonSoft,
    onErrorContainer = ExpenseCrimson
)

private val InteriorDarkScheme = darkColorScheme(
    primary = EmeraldPrimaryDark,
    onPrimary = EmeraldOnPrimaryDark,
    primaryContainer = EmeraldContainerDark,
    onPrimaryContainer = EmeraldOnContainerDark,
    secondary = BrassSecondaryDark,
    onSecondary = BrassOnSecondaryDark,
    secondaryContainer = BrassContainerDark,
    onSecondaryContainer = BrassOnContainerDark,
    background = ObsidianBackground,
    onBackground = ObsidianInkPrimary,
    surface = ObsidianSurface,
    onSurface = ObsidianInkPrimary,
    surfaceVariant = ObsidianSurfaceVariant,
    onSurfaceVariant = ObsidianInkSecondary,
    outline = ObsidianBorder,
    outlineVariant = ObsidianBorder,
    error = Color(0xFFF28B82),
    onError = Color(0xFF4A0E0A)
)

private val ParlourLightScheme = lightColorScheme(
    primary = RosePrimary,
    onPrimary = RoseOnPrimary,
    primaryContainer = RoseContainer,
    onPrimaryContainer = RoseOnContainer,
    secondary = ChampagneSecondary,
    onSecondary = Color.White,
    secondaryContainer = ChampagneContainer,
    onSecondaryContainer = ChampagneOnContainer,
    tertiary = EmeraldPrimary,
    onTertiary = Color.White,
    background = IvoryBackground,
    onBackground = InkPrimary,
    surface = WarmPaperSurface,
    onSurface = InkPrimary,
    surfaceVariant = StoneSurfaceVariant,
    onSurfaceVariant = InkSecondary,
    outline = HairlineBorder,
    outlineVariant = HairlineBorder,
    error = ExpenseCrimson,
    onError = Color.White,
    errorContainer = ExpenseCrimsonSoft,
    onErrorContainer = ExpenseCrimson
)

private val ParlourDarkScheme = darkColorScheme(
    primary = RosePrimaryDark,
    onPrimary = RoseOnPrimaryDark,
    primaryContainer = RoseContainerDark,
    onPrimaryContainer = RoseOnContainerDark,
    secondary = BrassSecondaryDark,
    onSecondary = BrassOnSecondaryDark,
    secondaryContainer = BrassContainerDark,
    onSecondaryContainer = BrassOnContainerDark,
    background = ObsidianBackground,
    onBackground = ObsidianInkPrimary,
    surface = ObsidianSurface,
    onSurface = ObsidianInkPrimary,
    surfaceVariant = ObsidianSurfaceVariant,
    onSurfaceVariant = ObsidianInkSecondary,
    outline = ObsidianBorder,
    outlineVariant = ObsidianBorder,
    error = Color(0xFFF28B82),
    onError = Color(0xFF4A0E0A)
)

private val CustomLightScheme = lightColorScheme(
    primary = IndigoPrimary,
    onPrimary = IndigoOnPrimary,
    primaryContainer = IndigoContainer,
    onPrimaryContainer = IndigoOnContainer,
    secondary = TerracottaSecondary,
    onSecondary = Color.White,
    secondaryContainer = TerracottaContainer,
    onSecondaryContainer = TerracottaOnContainer,
    tertiary = EmeraldPrimary,
    onTertiary = Color.White,
    background = IvoryBackground,
    onBackground = InkPrimary,
    surface = WarmPaperSurface,
    onSurface = InkPrimary,
    surfaceVariant = StoneSurfaceVariant,
    onSurfaceVariant = InkSecondary,
    outline = HairlineBorder,
    outlineVariant = HairlineBorder,
    error = ExpenseCrimson,
    onError = Color.White,
    errorContainer = ExpenseCrimsonSoft,
    onErrorContainer = ExpenseCrimson
)

private val CustomDarkScheme = darkColorScheme(
    primary = IndigoPrimaryDark,
    onPrimary = IndigoOnPrimaryDark,
    primaryContainer = IndigoContainerDark,
    onPrimaryContainer = IndigoOnContainerDark,
    secondary = BrassSecondaryDark,
    onSecondary = BrassOnSecondaryDark,
    secondaryContainer = BrassContainerDark,
    onSecondaryContainer = BrassOnContainerDark,
    background = ObsidianBackground,
    onBackground = ObsidianInkPrimary,
    surface = ObsidianSurface,
    onSurface = ObsidianInkPrimary,
    surfaceVariant = ObsidianSurfaceVariant,
    onSurfaceVariant = ObsidianInkSecondary,
    outline = ObsidianBorder,
    outlineVariant = ObsidianBorder,
    error = Color(0xFFF28B82),
    onError = Color(0xFF4A0E0A)
)

val BizLedgerShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun BizLedgerTheme(
    workspaceMode: WorkspaceThemeMode = WorkspaceThemeMode.INTERIOR,
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = when (workspaceMode) {
        WorkspaceThemeMode.INTERIOR -> if (darkTheme) InteriorDarkScheme else InteriorLightScheme
        WorkspaceThemeMode.PARLOUR -> if (darkTheme) ParlourDarkScheme else ParlourLightScheme
        WorkspaceThemeMode.CUSTOM -> if (darkTheme) CustomDarkScheme else CustomLightScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = BizLedgerTypography,
        shapes = BizLedgerShapes,
        content = content
    )
}
