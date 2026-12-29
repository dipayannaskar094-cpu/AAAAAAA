package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class RamBhavanSemanticColors(
    val paid: Color,
    val paidContainer: Color,
    val onPaidContainer: Color,
    val pending: Color,
    val pendingContainer: Color,
    val onPendingContainer: Color,
    val overdue: Color,
    val overdueContainer: Color,
    val onOverdueContainer: Color,
    val info: Color,
    val infoContainer: Color,
    val onInfoContainer: Color,
    val gold: Color,
    val goldContainer: Color,
    val borderSubtle: Color,
)

private val LightSemanticColors = RamBhavanSemanticColors(
    paid = PaidGreen,
    paidContainer = PaidGreenContainer,
    onPaidContainer = OnPaidGreenContainer,
    pending = PendingAmber,
    pendingContainer = PendingAmberContainer,
    onPendingContainer = OnPendingAmberContainer,
    overdue = OverdueRed,
    overdueContainer = OverdueRedContainer,
    onOverdueContainer = OnOverdueRedContainer,
    info = InfoBlue,
    infoContainer = InfoBlueContainer,
    onInfoContainer = OnInfoBlueContainer,
    gold = GoldAccent,
    goldContainer = GoldContainer,
    borderSubtle = BorderSubtle,
)

private val DarkSemanticColors = RamBhavanSemanticColors(
    paid = Color(0xFF4ADE80),
    paidContainer = Color(0xFF0C3B20),
    onPaidContainer = Color(0xFFBBF7D0),
    pending = Color(0xFFFBBF24),
    pendingContainer = Color(0xFF452C06),
    onPendingContainer = Color(0xFFFEF3C7),
    overdue = Color(0xFFF87171),
    overdueContainer = Color(0xFF4A1212),
    onOverdueContainer = Color(0xFFFECACA),
    info = Color(0xFF60A5FA),
    infoContainer = Color(0xFF102A54),
    onInfoContainer = Color(0xFFDBEAFE),
    gold = Color(0xFFF2B705),
    goldContainer = Color(0xFF3E2D00),
    borderSubtle = DarkOutline,
)

val LocalSemanticColors = staticCompositionLocalOf { LightSemanticColors }

private val LightColorScheme = lightColorScheme(
    primary = NavyPrimary,
    onPrimary = PureWhite,
    primaryContainer = NavyContainer,
    onPrimaryContainer = OnNavyContainer,
    secondary = GoldAccent,
    onSecondary = PureWhite,
    secondaryContainer = GoldContainer,
    onSecondaryContainer = OnGoldContainer,
    tertiary = InfoBlue,
    onTertiary = PureWhite,
    tertiaryContainer = InfoBlueContainer,
    onTertiaryContainer = OnInfoBlueContainer,
    background = SoftBackground,
    onBackground = TextPrimary,
    surface = PureWhite,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceSubtle,
    onSurfaceVariant = TextSecondary,
    outline = BorderOutline,
    outlineVariant = BorderSubtle,
    error = OverdueRed,
    onError = PureWhite,
    errorContainer = OverdueRedContainer,
    onErrorContainer = OnOverdueRedContainer,
)

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFF93B7E8),
    onPrimary = Color(0xFF06162E),
    primaryContainer = NavyPrimaryLight,
    onPrimaryContainer = Color(0xFFDCE6F5),
    secondary = Color(0xFFF2B705),
    onSecondary = Color(0xFF2B1F00),
    secondaryContainer = Color(0xFF4A3600),
    onSecondaryContainer = Color(0xFFFFE599),
    tertiary = Color(0xFF60A5FA),
    onTertiary = Color(0xFF07224C),
    tertiaryContainer = Color(0xFF143568),
    onTertiaryContainer = Color(0xFFDBEAFE),
    background = DarkBackground,
    onBackground = DarkTextPrimary,
    surface = DarkSurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkTextSecondary,
    outline = DarkOutline,
    outlineVariant = Color(0xFF1E3554),
    error = Color(0xFFF87171),
    onError = Color(0xFF3E0808),
    errorContainer = Color(0xFF5C1515),
    onErrorContainer = Color(0xFFFECACA),
)

val RamBhavanShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun RamBhavanTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val semanticColors = if (darkTheme) DarkSemanticColors else LightSemanticColors

    CompositionLocalProvider(LocalSemanticColors provides semanticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = RamBhavanShapes,
            content = content,
        )
    }
}

object RamBhavanTheme {
    val status: RamBhavanSemanticColors
        @Composable get() = LocalSemanticColors.current
}
