package com.uclone.restore.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** ToolBox-style grouped surfaces and floating controls; native content stays legible. */
object UCloneSpacing {
    val xxs = 4.dp
    val xs = 8.dp
    val sm = 12.dp
    val md = 16.dp
    val lg = 24.dp
    val xl = 32.dp
    val gutter = md
    val cardPadding = md
    val cardGap = sm
    val sectionGap = lg
    val rowMinHeight = 56.dp
    val touchTarget = 48.dp
}

object UCloneRadius {
    val card = 26.dp
    val row = 16.dp
    val button = 999.dp
    val control = 12.dp
    val small = 10.dp
    val sheet = 34.dp
}

object UCloneAlpha {
    const val primary = 0.92f
    const val secondary = 0.62f
    const val tertiary = 0.42f
    const val disabled = 0.38f
    const val pressOverlay = 0.06f
}

internal val UCloneGroupedCornerRadius = UCloneRadius.card
private val AccentLight = Color(0xFF0064D2)
private val AccentDark = Color(0xFF0A84FF)

@Immutable
data class ToneColors(val container: Color, val content: Color)

enum class StatusTone { SUCCESS, WARNING, DANGER, INFO, NEUTRAL }

@Immutable
data class UCloneSemanticColors(
    val success: Color,
    val onSuccess: Color,
    val successContainer: Color,
    val switchOn: Color,
    val actionPrimary: Color,
    val onActionPrimary: Color,
    val warning: Color,
    val onWarning: Color,
    val warningContainer: Color,
    val neutral: Color,
    val groupedSurface: Color,
    val elevatedSurface: Color,
    val separator: Color,
    val navigationSurface: Color,
    val glassHighlight: Color,
    val page: Color,
    val raised: Color,
    val scrim: Color,
    val successTone: ToneColors,
    val warningTone: ToneColors,
    val dangerTone: ToneColors,
    val infoTone: ToneColors,
    val neutralTone: ToneColors,
) {
    fun tone(tone: StatusTone): ToneColors = when (tone) {
        StatusTone.SUCCESS -> successTone
        StatusTone.WARNING -> warningTone
        StatusTone.DANGER -> dangerTone
        StatusTone.INFO -> infoTone
        StatusTone.NEUTRAL -> neutralTone
    }
}

private val LightSemanticColors = UCloneSemanticColors(
    success = Color(0xFF186A35),
    onSuccess = Color.White,
    successContainer = Color(0xFFE3F5E8),
    switchOn = Color(0xFF248A3D),
    actionPrimary = AccentLight,
    onActionPrimary = Color.White,
    warning = Color(0xFF934309),
    onWarning = Color.White,
    warningContainer = Color(0xFFFFF0DB),
    neutral = Color(0xFF48484A),
    groupedSurface = Color.White,
    elevatedSurface = Color(0xFFEFEFF0),
    separator = Color(0x1A3C3C43),
    navigationSurface = Color(0xFFFAFAFD),
    glassHighlight = Color(0xE6FFFFFF),
    page = Color(0xFFF2F2F7),
    raised = Color(0xFFFCFCFF),
    scrim = Color(0x30000000),
    successTone = ToneColors(Color(0xFFE3F5E8), Color(0xFF186A35)),
    warningTone = ToneColors(Color(0xFFFFF0DB), Color(0xFF934309)),
    dangerTone = ToneColors(Color(0xFFFDE6E8), Color(0xFFBE172A)),
    infoTone = ToneColors(Color(0xFFE0ECFA), Color(0xFF0057B6)),
    neutralTone = ToneColors(Color(0xFFEFEFF0), Color(0xFF48484A)),
)

private val DarkSemanticColors = UCloneSemanticColors(
    success = Color(0xFF55DD86),
    onSuccess = Color.Black,
    successContainer = Color(0xFF0F3319),
    switchOn = Color(0xFF30D158),
    actionPrimary = AccentDark,
    onActionPrimary = Color.Black,
    warning = Color(0xFFFFC276),
    onWarning = Color.Black,
    warningContainer = Color(0xFF3A2606),
    neutral = Color(0xFFC7C7CC),
    groupedSurface = Color(0xFF1C1C1E),
    elevatedSurface = Color(0xFF2C2C2E),
    separator = Color(0x29FFFFFF),
    navigationSurface = Color(0xFF28282C),
    glassHighlight = Color(0x38FFFFFF),
    page = Color.Black,
    raised = Color(0xFF242428),
    scrim = Color(0x6B000000),
    successTone = ToneColors(Color(0xFF0F3319), Color(0xFF55DD86)),
    warningTone = ToneColors(Color(0xFF3A2606), Color(0xFFFFC276)),
    dangerTone = ToneColors(Color(0xFF3D1218), Color(0xFFFF9292)),
    infoTone = ToneColors(Color(0xFF0D2A4D), Color(0xFF66B0FF)),
    neutralTone = ToneColors(Color(0xFF2C2C2E), Color(0xFFC7C7CC)),
)

private val LocalUCloneSemanticColors = staticCompositionLocalOf { LightSemanticColors }
private val LocalReduceTransparency = staticCompositionLocalOf { false }

val MaterialTheme.ucloneColors: UCloneSemanticColors
    @Composable
    @ReadOnlyComposable
    get() = LocalUCloneSemanticColors.current

@Composable
@ReadOnlyComposable
internal fun rememberReduceTransparencyEnabled(): Boolean = LocalReduceTransparency.current

private fun colorScheme(dark: Boolean, semantic: UCloneSemanticColors): ColorScheme {
    val onSurface = if (dark) Color(0xFFF6F6FA) else Color(0xFF101115)
    val accent = if (dark) AccentDark else AccentLight
    val secondaryText = if (dark) Color(0xFFB0B0BA) else Color(0xFF606069)
    val base = if (dark) darkColorScheme() else lightColorScheme()
    val primaryContainer = accent.copy(alpha = if (dark) 0.22f else 0.12f).compositeOver(semantic.groupedSurface)
    return base.copy(
        primary = accent,
        onPrimary = semantic.onActionPrimary,
        primaryContainer = primaryContainer,
        onPrimaryContainer = if (dark) semantic.infoTone.content else accent,
        secondary = accent,
        onSecondary = semantic.onActionPrimary,
        secondaryContainer = primaryContainer,
        onSecondaryContainer = if (dark) semantic.infoTone.content else accent,
        tertiary = semantic.warning,
        background = semantic.page,
        onBackground = onSurface,
        surface = semantic.page,
        onSurface = onSurface,
        surfaceVariant = semantic.elevatedSurface,
        onSurfaceVariant = secondaryText,
        surfaceContainerLowest = semantic.groupedSurface,
        surfaceContainerLow = semantic.groupedSurface,
        surfaceContainer = semantic.groupedSurface,
        surfaceContainerHigh = semantic.raised,
        surfaceContainerHighest = semantic.elevatedSurface,
        outline = onSurface.copy(alpha = UCloneAlpha.tertiary).compositeOver(semantic.groupedSurface),
        outlineVariant = semantic.separator.compositeOver(semantic.groupedSurface),
        scrim = semantic.scrim,
        error = semantic.dangerTone.content,
        onError = if (dark) Color.Black else Color.White,
        errorContainer = semantic.dangerTone.container,
        onErrorContainer = semantic.dangerTone.content,
    )
}

private const val Tabular = "tnum"

private fun style(size: Int, line: Int, weight: FontWeight) = TextStyle(
    fontFamily = FontFamily.SansSerif,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = line.sp,
    letterSpacing = 0.sp,
    fontFeatureSettings = Tabular,
)

private val UCloneTypography = Typography(
    headlineLarge = style(34, 41, FontWeight.Bold),
    headlineMedium = style(34, 41, FontWeight.Bold),
    headlineSmall = style(22, 28, FontWeight.SemiBold),
    titleLarge = style(22, 28, FontWeight.SemiBold),
    titleMedium = style(17, 22, FontWeight.SemiBold),
    titleSmall = style(15, 20, FontWeight.Medium),
    bodyLarge = style(17, 23, FontWeight.Normal),
    bodyMedium = style(15, 21, FontWeight.Normal),
    bodySmall = style(12, 16, FontWeight.Normal),
    labelLarge = style(16, 21, FontWeight.SemiBold),
    labelMedium = style(13, 18, FontWeight.Medium),
    labelSmall = style(12, 16, FontWeight.Medium),
)

internal val CollapsedTitleStyle = style(17, 22, FontWeight.SemiBold)

private val UCloneShapes = Shapes(
    extraSmall = RoundedCornerShape(UCloneRadius.small),
    small = RoundedCornerShape(UCloneRadius.control),
    medium = RoundedCornerShape(UCloneRadius.card),
    large = RoundedCornerShape(UCloneRadius.card),
    extraLarge = RoundedCornerShape(UCloneRadius.sheet),
)

@Composable
fun UCloneTheme(appearance: UCloneAppearance = UCloneAppearance(), content: @Composable () -> Unit) {
    val darkTheme = when (appearance.mode) {
        UCloneThemeMode.SYSTEM -> isSystemInDarkTheme()
        UCloneThemeMode.LIGHT -> false
        UCloneThemeMode.DARK -> true
    }
    val semantic = if (darkTheme) DarkSemanticColors else LightSemanticColors
    UpdateAppearanceSystemBars(darkTheme)
    CompositionLocalProvider(
        LocalUCloneSemanticColors provides semantic,
        LocalReduceTransparency provides appearance.reduceTransparency,
    ) {
        MaterialTheme(
            colorScheme = colorScheme(darkTheme, semantic),
            typography = UCloneTypography,
            shapes = UCloneShapes,
        ) {
            ReduceMotionProvider(content)
        }
    }
}
