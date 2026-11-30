plugins {
    id("com.android.application") version "9.5.2" apply false
    id("com.android.library") version "9.5.2" apply false
    // AGP 9 supplies Android Kotlin; do not also apply org.jetbrains.kotlin.android.
    id("org.jetbrains.kotlin.plugin.compose") version "2.4.21" apply false
    id("org.jetbrains.kotlin.plugin.parcelize") version "2.4.21" apply false
}
