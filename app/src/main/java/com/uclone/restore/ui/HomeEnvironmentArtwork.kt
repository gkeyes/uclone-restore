package com.uclone.restore.ui

import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/** UClone's own HTML `phone` and `clone` SVGs, including the gap between the two clone plates. */
internal object HomeEnvironmentGlyphs {
    val Main = lineGlyph(
        "Main user",
        "M9 2.75H15A3 3 0 0 1 18 5.75V18.25A3 3 0 0 1 15 21.25H9" +
            "A3 3 0 0 1 6 18.25V5.75A3 3 0 0 1 9 2.75Z M10 17.7h4",
    )
    val Clone = lineGlyph(
        "Clone user",
        "M5.8 7.8H11.8A3 3 0 0 1 14.8 10.8V17.8A3 3 0 0 1 11.8 20.8H5.8" +
            "A3 3 0 0 1 2.8 17.8V10.8A3 3 0 0 1 5.8 7.8Z " +
            "M9.5 7.5V6.2a3 3 0 0 1 3-3h5a3 3 0 0 1 3 3v6.6a3 3 0 0 1-3 3h-2.7",
    )

    private fun lineGlyph(name: String, commands: String): ImageVector =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f)
            .addPath(
                pathData = PathParser().parsePathString(commands).toNodes(),
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.75f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
            .build()
}

private data class ArtworkPalette(val a: Color, val b: Color, val line: Color, val ink: Color, val glow: Color)

private val LightArtwork = ArtworkPalette(
    Color(0xFFC5DEFF), Color(0xFF7CABFF), Color.White, Color(0xFF2965BC), Color(0xFF93B7F7),
)
private val DarkArtwork = ArtworkPalette(
    Color(0xFF345483), Color(0xFF203556), Color(0xFF9BC5FF), Color(0xFFB1D3FF), Color(0xFF557FBD),
)
private val orbit by lazy {
    Path().apply {
        moveTo(68f, 76f)
        cubicTo(82f, 52f, 119f, 29f, 155f, 25f)
        cubicTo(181f, 22f, 210f, 26f, 220f, 43f)
        cubicTo(234f, 70f, 196f, 91f, 159f, 100f)
        cubicTo(121f, 110f, 81f, 105f, 65f, 98f)
    }
}
private val arrow by lazy {
    Path().apply {
        moveTo(20f, 38f)
        lineTo(38f, 38f)
        moveTo(32f, 32f)
        lineTo(38f, 38f)
        lineTo(32f, 44f)
    }
}

/** Geometry and colors from the offline prototype's `artwork` SVG, without live sampling or assets. */
@Composable
internal fun HomeEnvironmentArtwork(modifier: Modifier = Modifier) {
    val colors = if (MaterialTheme.ucloneColors.page.luminance() < 0.5f) DarkArtwork else LightArtwork
    Canvas(modifier) {
        // SVG viewBox 0 0 242 130, preserveAspectRatio xMidYMid meet.
        val factor = minOf(size.width / 242f, size.height / 130f)
        if (factor <= 0f) return@Canvas
        withTransform({
            translate((size.width - 242f * factor) / 2f, (size.height - 130f * factor) / 2f)
            scale(factor, factor, pivot = Offset.Zero)
        }) {
            drawArtwork(colors)
        }
    }
}

private fun DrawScope.drawArtwork(colors: ArtworkPalette) {
    withTransform({
        translate(159f, 83f)
        scale(91f, 43f, pivot = Offset.Zero)
    }) {
        drawCircle(
            brush = Brush.radialGradient(listOf(colors.glow.copy(alpha = 0.38f), colors.glow.copy(alpha = 0f)),
                center = Offset.Zero, radius = 1f),
            center = Offset.Zero,
            radius = 1f,
        )
    }
    drawPath(orbit, colors.ink.copy(alpha = 0.22f),
        style = Stroke(width = 1f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(2f, 5f))))

    withTransform({ translate(145f, 22f); rotate(14f, pivot = Offset.Zero) }) {
        plateBox(1f, 4f, 53f, 74f, 15f, colors.b.copy(alpha = 0.27f))
        gradientPlate(53f, 74f, 15f, Brush.linearGradient(
            listOf(colors.line.copy(alpha = 0.95f), colors.a), start = Offset.Zero, end = Offset(1f, 1f),
        ))
        plateBox(0f, 0f, 53f, 74f, 15f, colors.line.copy(alpha = 0.85f), outline = true)
        plateBox(3f, 3f, 47f, 68f, 12f, colors.ink.copy(alpha = 0.15f), outline = true)
        plateBox(19f, 8f, 15f, 3f, 1.5f, colors.ink.copy(alpha = 0.31f))
        plateBox(17f, 24f, 20f, 26f, 4f, colors.ink.copy(alpha = 0.36f), outline = true)
        val innerInk = colors.ink.copy(alpha = 0.35f)
        drawLine(innerInk, Offset(22f, 32f), Offset(32f, 32f), strokeWidth = 1f, cap = StrokeCap.Round)
        drawLine(innerInk, Offset(22f, 37f), Offset(32f, 37f), strokeWidth = 1f, cap = StrokeCap.Round)
        drawLine(innerInk, Offset(22f, 42f), Offset(29f, 42f), strokeWidth = 1f, cap = StrokeCap.Round)
    }
    withTransform({ translate(102f, 39f); rotate(-13f, pivot = Offset.Zero) }) {
        plateBox(2f, 4f, 59f, 74f, 16f, colors.b.copy(alpha = 0.36f))
        gradientPlate(59f, 74f, 16f, Brush.linearGradient(
            0f to colors.line.copy(alpha = 0.91f), 0.55f to colors.a, 1f to colors.b,
            start = Offset.Zero, end = Offset(0.92f, 1f),
        ))
        plateBox(0f, 0f, 59f, 74f, 16f, colors.line.copy(alpha = 0.85f), outline = true)
        plateBox(3f, 3f, 53f, 68f, 13f, colors.ink.copy(alpha = 0.18f), outline = true)
        plateBox(22f, 8f, 15f, 3f, 1.5f, colors.ink.copy(alpha = 0.34f))
        drawPath(arrow, colors.ink.copy(alpha = 0.82f),
            style = Stroke(width = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawLine(colors.line.copy(alpha = 0.85f), Offset(22f, 61f), Offset(37f, 61f),
            strokeWidth = 2f, cap = StrokeCap.Round)
    }
    drawCircle(colors.ink.copy(alpha = 0.42f), radius = 2.6f, center = Offset(75f, 75f))
    drawCircle(colors.ink.copy(alpha = 0.4f), radius = 2.6f, center = Offset(213f, 44f))
    val cross = colors.ink.copy(alpha = 0.38f)
    drawLine(cross, Offset(203f, 88f), Offset(203f, 101f), strokeWidth = 1.1f, cap = StrokeCap.Round)
    drawLine(cross, Offset(196.5f, 94.5f), Offset(209.5f, 94.5f), strokeWidth = 1.1f, cap = StrokeCap.Round)
}

private fun DrawScope.gradientPlate(width: Float, height: Float, radius: Float, brush: Brush) {
    // Normalize the fill only; this exactly models gradientUnits="objectBoundingBox".
    withTransform({ scale(width, height, pivot = Offset.Zero) }) {
        drawRoundRect(brush, topLeft = Offset.Zero, size = Size(1f, 1f),
            cornerRadius = CornerRadius(radius / width, radius / height))
    }
}

private fun DrawScope.plateBox(
    x: Float, y: Float, width: Float, height: Float, radius: Float, color: Color, outline: Boolean = false,
) {
    drawRoundRect(color, topLeft = Offset(x, y), size = Size(width, height), cornerRadius = CornerRadius(radius),
        style = if (outline) Stroke(width = 1f) else Fill)
}
