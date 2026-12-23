package com.github.avbox.osc.ui.theme

import com.github.avbox.osc.util.DefaultThemeSeedArgb
import com.github.avbox.osc.util.ThemeMode
import com.github.avbox.osc.util.ThemeSource
import com.materialkolor.PaletteStyle

data class ThemeConfig(
    val source: Int,
    val mode: Int,
    val seedArgb: Int,
    val style: PaletteStyle,
    val pureBlack: Boolean,
    val neumorphic: Boolean = true,
)

val DefaultPaletteStyle: PaletteStyle = PaletteStyle.TonalSpot

val DefaultThemeConfig: ThemeConfig = ThemeConfig(
    source = ThemeSource.SYSTEM,
    mode = ThemeMode.FOLLOW_SYSTEM,
    seedArgb = DefaultThemeSeedArgb,
    style = DefaultPaletteStyle,
    pureBlack = false,
)

/** 默认灰色种子("无色")固定用单色样式,保证不带任何彩色;其他颜色按所选样式。 */
fun themePaletteStyle(name: String, seedArgb: Int): PaletteStyle =
    if (seedArgb == DefaultThemeSeedArgb || isGray(seedArgb)) PaletteStyle.Monochrome else paletteStyleByName(name)

private fun isGray(argb: Int): Boolean {
    val red = argb shr 16 and 0xFF
    return red == (argb shr 8 and 0xFF) && red == (argb and 0xFF)
}

fun paletteStyleByName(name: String): PaletteStyle =
    runCatching { PaletteStyle.valueOf(name) }.getOrDefault(DefaultPaletteStyle)
