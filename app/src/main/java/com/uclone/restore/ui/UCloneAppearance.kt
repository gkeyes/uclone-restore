package com.uclone.restore.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

/** Appearance preferences are independent of the task settings snapshot and workspace. */
enum class UCloneThemeMode(val label: String) {
    SYSTEM("跟随系统"),
    LIGHT("浅色"),
    DARK("深色"),
}

@Immutable
data class UCloneAppearance(
    val mode: UCloneThemeMode = UCloneThemeMode.SYSTEM,
    val reduceTransparency: Boolean = false,
)

private const val AppearancePreferencesName = "uclone_appearance"
private const val ModeKey = "mode"
private const val ReduceTransparencyKey = "reduce_transparency"

@Composable
internal fun rememberUCloneAppearance(): MutableState<UCloneAppearance> {
    val context = LocalContext.current.applicationContext
    val preferences = remember(context) {
        context.getSharedPreferences(AppearancePreferencesName, Context.MODE_PRIVATE)
    }
    val state = remember(preferences) {
        val storedMode = preferences.getString(ModeKey, null)
        mutableStateOf(
            UCloneAppearance(
                mode = UCloneThemeMode.entries.firstOrNull { it.name == storedMode } ?: UCloneThemeMode.SYSTEM,
                reduceTransparency = preferences.getBoolean(ReduceTransparencyKey, false),
            ),
        )
    }
    val current = state.value
    LaunchedEffect(preferences, current) {
        preferences.edit()
            .putString(ModeKey, current.mode.name)
            .putBoolean(ReduceTransparencyKey, current.reduceTransparency)
            .apply()
    }
    return state
}

@Composable
internal fun UpdateAppearanceSystemBars(dark: Boolean) {
    val view = LocalView.current
    if (view.isInEditMode) return
    val window = view.context.findAppearanceActivity()?.window ?: return
    SideEffect {
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = !dark
            isAppearanceLightNavigationBars = !dark
        }
    }
}

private tailrec fun Context.findAppearanceActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> if (baseContext === this) null else baseContext.findAppearanceActivity()
    else -> null
}
