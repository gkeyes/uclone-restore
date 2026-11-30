package com.uclone.restore.ui

import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.opacity
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.isRuntimeShaderSupported
import com.kyant.backdrop.shadow.Shadow
import com.kyant.shapes.Capsule
import com.kyant.shapes.RoundedRectangle

/*
 * Optical parameters follow ToolBox-Android (91a1c72, MIT, Copyright (c) 2026 Jian Chen).
 * Its LiquidBottomTabs design comes from Kyant0/AndroidLiquidGlass, catalog @ 65ab177,
 * Copyright Kyant, licensed under Apache 2.0 (https://www.apache.org/licenses/LICENSE-2.0).
 * UClone uses Backdrop 2.0.1, Shapes 1.2.1, and its own accessible tab/reading layers;
 * no ToolBox component or vendored gesture implementation is included.
 */

internal enum class GlassRole {
    Navigation,
    SelectionLens,
    BottomNavigation,
    ToolbarControl,
    PrimaryAction,
}

private data class GlassSpec(
    val blurDp: Float,
    val refractionHeightDp: Float,
    val refractionAmountDp: Float,
    val surfaceAlpha: Float,
    val useVibrancy: Boolean,
)

internal val GlassCapsuleShape = Capsule()

private val LocalGlassBackdrop = compositionLocalOf<Backdrop?> { null }
private val LocalReduceMotionEnabled = staticCompositionLocalOf { false }

@Composable
internal fun GlassBackdropHost(
    modifier: Modifier = Modifier,
    background: @Composable BoxScope.() -> Unit,
    overlay: @Composable BoxScope.() -> Unit,
) {
    // Backdrop's AGSL lens (not just RenderEffect blur) needs API 33 and a HW window.
    val reduceTransparency = rememberReduceTransparencyEnabled()
    val capture = !reduceTransparency && isRuntimeShaderSupported() && LocalView.current.isHardwareAccelerated
    val backdrop = if (capture) rememberLayerBackdrop() else null
    Box(modifier) {
        // The page and chrome are siblings. Don't capture the tab labels, highlights or lens.
        CompositionLocalProvider(LocalGlassBackdrop provides null) {
            Box(
                modifier = Modifier.matchParentSize()
                    .then(if (backdrop != null) Modifier.layerBackdrop(backdrop) else Modifier),
                content = background,
            )
        }
        CompositionLocalProvider(LocalGlassBackdrop provides backdrop) {
            overlay()
        }
    }
}

@Composable
internal fun Modifier.scrolledGlassChrome(page: Color, visibility: () -> Float): Modifier {
    val backdrop = LocalGlassBackdrop.current
    if (backdrop == null) return graphicsLayer { alpha = visibility() }.background(page)
    val dark = page.luminance() < 0.5f
    return graphicsLayer {
        alpha = visibility()
        compositingStrategy = CompositingStrategy.Offscreen
    }.drawWithContent {
        drawContent()
        drawRect(
            Brush.verticalGradient(0f to Color.Black, 0.68f to Color.Black, 1f to Color.Transparent),
            blendMode = BlendMode.DstIn,
        )
    }.drawBackdrop(
        backdrop = backdrop,
        shape = { RectangleShape },
        effects = { if (!size.isEmpty()) blur(10.dp.toPx()) },
        highlight = null,
        shadow = null,
        onDrawSurface = { drawRect(page.copy(alpha = if (dark) 0.72f else 0.69f)) },
    )
}

@Composable
internal fun LiquidGlassSurface(
    role: GlassRole,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: (() -> Unit)? = null,
    tint: Color = Color.Unspecified,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    content: @Composable BoxScope.() -> Unit,
) {
    val backdrop = LocalGlassBackdrop.current
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    val pressed by interactionSource.collectIsPressedAsState()
    val reduceMotion = rememberReduceMotionEnabled()
    val scale by animateFloatAsState(
        targetValue = if (!reduceMotion && pressed && enabled && onClick != null) UCloneMotion.PressedScale else 1f,
        animationSpec = when {
            reduceMotion -> androidx.compose.animation.core.snap()
            pressed -> UCloneMotion.pressIn()
            else -> UCloneMotion.pressRelease()
        },
        label = "liquidGlassPress",
    )
    val pressAlpha by animateFloatAsState(
        targetValue = if (reduceMotion && pressed && enabled && onClick != null) 0.82f else 1f,
        animationSpec = tween(150),
        label = "liquidGlassPressFade",
    )
    val shape = role.shape()
    val spec = role.spec()
    val navigationSurface = MaterialTheme.ucloneColors.navigationSurface.copy(alpha = 1f)
    val isLightSurface = navigationSurface.luminance() > 0.5f
    val surfaceAlpha = when (role) {
        GlassRole.BottomNavigation -> bottomTabTintAlpha(navigationSurface)
        GlassRole.ToolbarControl -> if (isLightSurface) 0.48f else 0.58f
        else -> spec.surfaceAlpha
    }
    val surfaceColor = (if (tint.isSpecified) tint else when (role) {
        GlassRole.SelectionLens, GlassRole.PrimaryAction -> MaterialTheme.colorScheme.primary
        else -> navigationSurface
    }).copy(alpha = surfaceAlpha)
    val opticalModifier = if (backdrop != null) {
        Modifier.drawBackdrop(
            backdrop = backdrop,
            shape = { shape },
            effects = {
                // Backdrop 2.0.1 also observes its effect block on attach, before layout.
                if (!size.isEmpty()) {
                    if (spec.useVibrancy) vibrancy()
                    blur(spec.blurDp.dp.toPx())
                    lens(
                        refractionHeight = spec.refractionHeightDp.dp.toPx(),
                        refractionAmount = spec.refractionAmountDp.dp.toPx(),
                        depthEffect = role != GlassRole.BottomNavigation,
                    )
                }
            },
            highlight = {
                if (role == GlassRole.BottomNavigation) {
                    Highlight.Default.copy(alpha = if (isLightSurface) 0.48f else 0.32f)
                } else {
                    Highlight.Default
                }
            },
            shadow = { if (role == GlassRole.ToolbarControl) Shadow(radius = 14.dp) else Shadow.Default },
            layerBlock = if (onClick != null) ({
                scaleX = scale
                scaleY = scale
            }) else null,
            onDrawSurface = { drawRect(surfaceColor) },
        )
    } else {
        Modifier
            .background(surfaceColor.compositeOver(navigationSurface), shape)
            .border(0.5.dp, MaterialTheme.ucloneColors.separator, shape)
    }
    val clickableModifier = if (onClick != null) {
        Modifier.clickable(
            interactionSource = interactionSource,
            indication = null,
            enabled = enabled,
            role = Role.Button,
            onClick = onClick,
        )
    } else {
        Modifier
    }
    val focusRing = if (focused && enabled && onClick != null) {
        Modifier.border(1.dp, MaterialTheme.colorScheme.primary, shape)
    } else {
        Modifier
    }
    Box(
        modifier = modifier
            .then(opticalModifier)
            .then(focusRing)
            .then(clickableModifier)
            .alpha((if (enabled) 1f else 0.45f) * pressAlpha),
        contentAlignment = Alignment.Center,
    ) {
        CompositionLocalProvider(LocalContentColor provides contentColor) {
            content()
        }
    }
}

private const val LiftedBackdropAlpha = 0.08f
private const val TabLabelMinimumContrast = 4.5f

// One tint for the entire capsule, including the reading area. Keep a stronger dark tint
// so white labels remain legible against bright backdrops, even as the lens lifts.
private fun bottomTabTintAlpha(surface: Color): Float = if (surface.luminance() > 0.5f) 0.62f else 0.76f

@Immutable
internal data class GlassTabPalette(
    val selectionInk: Color,
    val selectedForeground: Color,
    val unselectedForeground: Color,
)

@Composable
internal fun glassTabPalette(): GlassTabPalette {
    val surface = MaterialTheme.ucloneColors.navigationSurface
    val colors = MaterialTheme.colorScheme
    return remember(surface, colors) {
        val isLight = surface.luminance() > 0.5f
        val extreme = if (isLight) Color.Black else Color.White
        val selectionInk = if (isLight) Color(0xFF1F2D42).copy(alpha = 0.065f)
        else Color(0xFFDEE7FC).copy(alpha = 0.075f)
        // Bound contrast against black/white scenery even while the lifted lens adds its own sample.
        val baseTint = surface.copy(alpha = bottomTabTintAlpha(surface))
        val worstBacking = selectionInk.compositeOver(
            extreme.copy(alpha = LiftedBackdropAlpha).compositeOver(baseTint.compositeOver(extreme)),
        )
        GlassTabPalette(
            selectionInk = selectionInk,
            selectedForeground = readableTabColor(colors.primary, colors.onSurface, worstBacking),
            unselectedForeground = readableTabColor(colors.onSurface, colors.onSurface, worstBacking),
        )
    }
}

private fun readableTabColor(preferred: Color, neutral: Color, background: Color): Color {
    val backgroundLuminance = background.luminance()
    fun contrast(color: Color): Float {
        val luminance = color.luminance()
        return (maxOf(luminance, backgroundLuminance) + 0.05f) / (minOf(luminance, backgroundLuminance) + 0.05f)
    }
    if (contrast(preferred) >= TabLabelMinimumContrast) return preferred
    if (contrast(neutral) < TabLabelMinimumContrast) {
        return if (contrast(Color.Black) >= contrast(Color.White)) Color.Black else Color.White
    }
    var low = 0f
    var high = 1f
    repeat(8) {
        val middle = (low + high) / 2f
        if (contrast(lerp(preferred, neutral, middle)) >= TabLabelMinimumContrast) high = middle else low = middle
    }
    return lerp(preferred, neutral, high)
}

/** A flat neutral selection at rest; pressure reveals and deforms a second native lens. */
@Composable
internal fun LiquidSelectionLens(
    ink: Color,
    lift: () -> Float,
    deform: GraphicsLayerScope.() -> Unit,
    modifier: Modifier = Modifier,
) {
    val backdrop = LocalGlassBackdrop.current
    val material = if (backdrop != null) {
        Modifier.drawBackdrop(
            backdrop = backdrop,
            shape = { GlassCapsuleShape },
            effects = {
                val progress = lift()
                if (progress > 0f && !size.isEmpty()) {
                    lens(10.dp.toPx() * progress, 14.dp.toPx() * progress, chromaticAberration = true)
                    // Limit a second sample of the scene so the reading layer stays neutral.
                    opacity(LiftedBackdropAlpha * progress)
                }
            },
            highlight = { lift().takeIf { it > 0f }?.let { Highlight.Default.copy(alpha = 0.45f * it) } },
            shadow = { lift().takeIf { it > 0f }?.let { Shadow(radius = 8.dp, alpha = 0.35f * it) } },
            layerBlock = deform,
            onDrawBackdrop = { drawSample -> if (lift() > 0f) drawSample() },
            onDrawSurface = { drawRect(ink) },
        )
    } else {
        Modifier.graphicsLayer(deform).background(ink, GlassCapsuleShape)
    }
    Box(modifier.then(material))
}

@Composable
internal fun ReduceMotionProvider(content: @Composable () -> Unit) {
    val reduceMotion = observeReduceMotionEnabled()
    CompositionLocalProvider(LocalReduceMotionEnabled provides reduceMotion, content = content)
}

@Composable
internal fun rememberReduceMotionEnabled(): Boolean = LocalReduceMotionEnabled.current

@Composable
private fun observeReduceMotionEnabled(): Boolean {
    val context = LocalContext.current
    var reduceMotion by remember(context) {
        mutableStateOf(context.contentResolver.animatorDurationScale() == 0f)
    }
    DisposableEffect(context) {
        val resolver = context.contentResolver
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                reduceMotion = resolver.animatorDurationScale() == 0f
            }
        }
        resolver.registerContentObserver(
            Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE),
            false,
            observer,
        )
        onDispose { resolver.unregisterContentObserver(observer) }
    }
    return reduceMotion
}

private fun android.content.ContentResolver.animatorDurationScale(): Float = runCatching {
    Settings.Global.getFloat(this, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
}.getOrDefault(1f)

private fun GlassRole.shape(): Shape = when (this) {
    GlassRole.Navigation,
    GlassRole.SelectionLens,
    GlassRole.BottomNavigation,
    -> GlassCapsuleShape

    GlassRole.ToolbarControl, GlassRole.PrimaryAction -> RoundedRectangle(UCloneRadius.card)
}

private fun GlassRole.spec(): GlassSpec = when (this) {
    GlassRole.Navigation -> GlassSpec(
        blurDp = 2f,
        refractionHeightDp = 16f,
        refractionAmountDp = 32f,
        // The top bar embeds controls directly, without the tab bar's reading layer.
        surfaceAlpha = 0.72f,
        useVibrancy = true,
    )

    GlassRole.SelectionLens -> GlassSpec(
        blurDp = 8f,
        refractionHeightDp = 12f,
        refractionAmountDp = 14f,
        surfaceAlpha = 0.12f,
        useVibrancy = true,
    )

    GlassRole.BottomNavigation -> GlassSpec(
        // Soften text moving behind the glass without hiding the colour and shapes below.
        blurDp = 6f,
        refractionHeightDp = 16f,
        refractionAmountDp = 14f,
        surfaceAlpha = 0.66f,
        useVibrancy = true,
    )

    GlassRole.ToolbarControl -> GlassSpec(
        blurDp = 9f,
        refractionHeightDp = 12f,
        refractionAmountDp = 16f,
        surfaceAlpha = 0.72f,
        useVibrancy = true,
    )

    GlassRole.PrimaryAction -> GlassSpec(
        blurDp = 8f,
        refractionHeightDp = 12f,
        refractionAmountDp = 18f,
        surfaceAlpha = 0.16f,
        useVibrancy = true,
    )
}

@Preview(showBackground = true, widthDp = 360, heightDp = 180)
@Composable
private fun LiquidGlassPreview() {
    UCloneTheme {
        GlassBackdropHost(
            modifier = Modifier.fillMaxSize(),
            background = {
                Column(
                    Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    repeat(3) { index ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .height(44.dp)
                                .background(
                                    if (index == 1) MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.ucloneColors.groupedSurface,
                                    RoundedRectangle(12.dp),
                                ),
                        ) {}
                    }
                }
            },
            overlay = {
                LiquidGlassSurface(
                    role = GlassRole.Navigation,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(12.dp)
                        .fillMaxWidth()
                        .height(64.dp),
                ) {
                    Text("首页   App   数据   历史   设置")
                }
                LiquidGlassSurface(
                    role = GlassRole.SelectionLens,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = 18.dp, bottom = 18.dp)
                        .size(width = 58.dp, height = 52.dp),
                    tint = MaterialTheme.colorScheme.primary,
                ) {}
            },
        )
    }
}
