package com.github.avbox.osc.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.draw.innerShadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp

/** 当前是否为拟物(新拟物)风格,以及是否深色 —— 阴影的明暗两色随之变化。 */
data class NeumorphicStyle(val enabled: Boolean, val dark: Boolean)

val LocalNeumorphic = staticCompositionLocalOf { NeumorphicStyle(enabled = false, dark = false) }

private val LightBase = Color(0xFFE8E9ED)
private val DarkBase = Color(0xFF2A2C30)

/** 新拟物要求卡片与背景同色,层次全靠阴影,所以把各级底色统一到一个中性灰。 */
fun ColorScheme.toNeumorphic(dark: Boolean, tint: Color?): ColorScheme {
    val neutral = if (dark) DarkBase else LightBase
    // 选了颜色时让底色也带上一点,否则只有个别按钮变色,看起来像没生效。
    val base = if (tint != null) lerp(neutral, tint, 0.14f) else neutral
    val raised = lerp(base, if (dark) Color.White else Color.Black, 0.05f)
    val accent = lerp(base, primary, if (tint != null) 0.32f else 0.16f)
    return copy(
        background = base,
        surface = base,
        surfaceDim = base,
        surfaceBright = base,
        surfaceContainerLowest = base,
        surfaceContainerLow = base,
        surfaceContainer = base,
        surfaceContainerHigh = raised,
        surfaceContainerHighest = raised,
        primaryContainer = accent,
        onPrimaryContainer = onSurface,
        secondaryContainer = accent,
        onSecondaryContainer = onSurface,
    )
}

/** 左上亮、右下暗的双阴影;非拟物风格时原样返回。须放在 clip 之前。 */
@Composable
fun Modifier.neumorphic(shape: Shape): Modifier {
    val style = LocalNeumorphic.current
    if (!style.enabled) return this
    val light = if (style.dark) Color.White.copy(alpha = 0.07f) else Color.White.copy(alpha = 0.95f)
    val shade = if (style.dark) Color.Black.copy(alpha = 0.55f) else Color(0xFF9A9DA8).copy(alpha = 0.55f)
    return this
        .dropShadow(shape, Shadow(radius = 10.dp, color = light, offset = DpOffset((-4).dp, (-4).dp)))
        .dropShadow(shape, Shadow(radius = 12.dp, color = shade, offset = DpOffset(5.dp, 5.dp)))
}

/** 凹槽:内侧左上暗、右下亮,用于输入框一类"按进去"的控件。须放在 background 之后。 */
@Composable
fun Modifier.neumorphicInset(shape: Shape): Modifier {
    val style = LocalNeumorphic.current
    if (!style.enabled) return this
    val light = if (style.dark) Color.White.copy(alpha = 0.08f) else Color.White
    val shade = if (style.dark) Color.Black.copy(alpha = 0.6f) else Color(0xFF9A9DA8).copy(alpha = 0.6f)
    return this
        .innerShadow(shape, Shadow(radius = 7.dp, color = shade, offset = DpOffset(3.dp, 3.dp)))
        .innerShadow(shape, Shadow(radius = 7.dp, color = light, offset = DpOffset((-3).dp, (-3).dp)))
}
