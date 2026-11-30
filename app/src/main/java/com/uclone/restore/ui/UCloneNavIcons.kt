package com.uclone.restore.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/** Rounded, 24-unit line glyphs from UClone's own HTML prototype. */
internal object UCloneNavIcons {
    val Home = lineIcon("Home", "M3 10 12 3 21 10 M5.5 9.5 V20 H18.5 V9.5 M10 20 V14 H14 V20")
    val Apps = lineIcon("Apps", buildString {
        for (y in listOf(3f, 14f)) {
            for (x in listOf(3f, 14f)) append(roundedBox(x, y, 7f, 7f, 1.8f))
        }
    })
    val Archive = lineIcon(
        "Archive",
        roundedBox(3f, 7f, 18f, 13f, 2.5f) + "M2.7 7 V5 a1 1 0 0 1 1 -1 h16.6 a1 1 0 0 1 1 1 v2 M9 11 h6",
    )
    val History = lineIcon("History", "M3 12 a9 9 0 1 1 2.4 6.1 M3 5 v7 h7 M12 7.2 v5.2 l3.3 2")
    val Settings = lineIcon(
        "Settings",
        "M9.7 3.2 h4.6 l.6 2.1 1.5 .9 2.1 -.5 2.3 4 -1.5 1.6 v1.7 l1.5 1.6 -2.3 4 " +
            "-2.1 -.5 -1.5 .9 -.6 2.1 H9.7 L9.1 19 l-1.5 -.9 -2.1 .5 -2.3 -4 1.5 -1.6 v-1.7 " +
            "L3.2 9.7 l2.3 -4 2.1 .5 1.5 -.9 z " + ring(12f, 12.1f, 3.15f),
    )
    val Brand = lineIcon(
        "UClone",
        roundedBox(3f, 8f, 11f, 12f, 3f) +
            "M9 8 V7 a3 3 0 0 1 3 -3 h6 a3 3 0 0 1 3 3 v6 a3 3 0 0 1 -3 3 h-4 M6.5 14 h4 l-1.6 -1.6 M10.5 14 l-1.6 1.6",
    )
    val Back = lineIcon("Back", "M14 5 7 12 14 19", autoMirror = true)
    val Moon = lineIcon("Moon", "M20.5 14 A8.9 8.9 0 0 1 10 3.4 9 9 0 1 0 20.5 14 Z")
    val Sun = lineIcon(
        "Sun",
        ring(12f, 12f, 4f) + "M12 2 v2 m0 16 v2 M4.93 4.93 l1.42 1.42 m11.3 11.3 l1.42 1.42 " +
            "M2 12 h2 m16 0 h2 M4.93 19.07 l1.42 -1.42 m11.3 -11.3 l1.42 -1.42",
    )
    val Tasks = lineIcon(
        "Tasks",
        roundedBox(5f, 4.5f, 14f, 16f, 2.5f) + "M9 4.5 v-1 h6 v1 m-6 5 h6 m-6 4 h6 m-6 4 h3",
    )
}

private fun roundedBox(x: Float, y: Float, width: Float, height: Float, radius: Float): String {
    val h = width - 2f * radius
    val v = height - 2f * radius
    return "M${x + radius} $y h$h a$radius $radius 0 0 1 $radius $radius v$v " +
        "a$radius $radius 0 0 1 ${-radius} $radius h${-h} a$radius $radius 0 0 1 ${-radius} ${-radius} " +
        "v${-v} a$radius $radius 0 0 1 $radius ${-radius} z "
}

private fun ring(x: Float, y: Float, radius: Float): String =
    "M$x ${y - radius} a$radius $radius 0 1 0 0 ${2f * radius} a$radius $radius 0 1 0 0 ${-2f * radius} z "

private fun lineIcon(name: String, commands: String, autoMirror: Boolean = false): ImageVector =
    ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f, autoMirror = autoMirror)
        .addPath(
            pathData = PathParser().parsePathString(commands).toNodes(),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.75f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
        .build()
