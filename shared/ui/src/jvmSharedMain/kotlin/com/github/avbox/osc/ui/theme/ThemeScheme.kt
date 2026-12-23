package com.github.avbox.osc.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import com.github.avbox.osc.util.ThemeMode
import com.github.avbox.osc.util.ThemeSource
import com.materialkolor.PaletteStyle
import com.materialkolor.dynamicColorScheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

fun ThemeConfig.isDark(systemDark: Boolean): Boolean = when (mode) {
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
    else -> systemDark
}

fun resolveThemeScheme(platformScheme: ColorScheme?, config: ThemeConfig, dark: Boolean): ColorScheme = when {
    config.source == ThemeSource.CUSTOM -> customScheme(config.seedArgb, dark, config.style)
    platformScheme != null -> platformScheme
    dark -> darkColorScheme()
    else -> lightColorScheme()
}

private val schemeCache = ConcurrentHashMap<Triple<Int, Boolean, PaletteStyle>, ColorScheme>()

fun customScheme(seedArgb: Int, isDark: Boolean, style: PaletteStyle): ColorScheme =
    schemeCache.getOrPut(Triple(seedArgb, isDark, style)) {
        dynamicColorScheme(seedColor = Color(seedArgb), isDark = isDark, style = style)
    }

private val previewCache = ConcurrentHashMap<Pair<Int, PaletteStyle>, ColorScheme>()

suspend fun previewThemeScheme(seedArgb: Int, style: PaletteStyle): ColorScheme {
    previewCache[seedArgb to style]?.let { return it }
    return withContext(Dispatchers.Default) {
        previewCache.getOrPut(seedArgb to style) {
            dynamicColorScheme(seedColor = Color(seedArgb), isDark = false, style = style)
        }
    }
}

/**
 * 配色算法只取种子色的色相与彩度,亮度会被丢掉;这里让主色直接用所选颜色,亮度调节才看得出来。
 * 只在对比度太差(深色底配很暗、浅色底配很亮)时往回拉一点。
 */
fun ColorScheme.withSeedColor(seed: Color, dark: Boolean): ColorScheme {
    val main = when {
        dark && seed.luminance() < 0.08f -> lerp(seed, Color.White, 0.35f)
        !dark && seed.luminance() > 0.5f -> lerp(seed, Color.Black, 0.35f)
        else -> seed
    }
    val onMain = if (main.luminance() > 0.35f) Color.Black else Color.White
    return copy(primary = main, onPrimary = onMain)
}
