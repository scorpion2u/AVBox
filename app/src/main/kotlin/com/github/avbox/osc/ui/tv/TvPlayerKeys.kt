package com.github.avbox.osc.ui.tv

import android.view.KeyEvent
import com.github.avbox.osc.ui.platform.PlatformToast
import com.github.avbox.osc.ui.player.PlayContainer

private const val SEEK_STEP_MS = 10_000L

/** 全屏点播的遥控器按键。返回 false 时交给 Compose 的焦点系统。 */
fun PlayContainer.handleTvKey(event: KeyEvent): Boolean {
    val view = kernelView ?: return false
    val state = playerController.getUiState()
    val panelOpen = state.selectDialog != null || state.paramsSheet != null ||
        state.danmuSettingSheet != null || state.danmuSearchSheet != null ||
        state.subtitleSheet != null || state.subtitleSearchSheet != null ||
        state.castSheet != null || state.episodeSheetOpen
    if (panelOpen) return false
    // 控制栏显示时,方向键和 OK 用来在按钮间移动。
    val free = !state.controlsVisible && !state.locked
    val action: () -> Unit = when (event.keyCode) {
        KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> {
            { view.togglePlay() }
        }
        KeyEvent.KEYCODE_MEDIA_NEXT -> {
            { playNext(false) }
        }
        KeyEvent.KEYCODE_MEDIA_PREVIOUS -> {
            { playPrevious() }
        }
        KeyEvent.KEYCODE_MENU -> {
            { toggleControllerControls() }
        }
        KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> {
            if (!free) return false
            ({ view.togglePlay() })
        }
        KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN -> {
            if (!free) return false
            ({ toggleControllerControls() })
        }
        KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT -> {
            if (!free) return false
            val forward = event.keyCode == KeyEvent.KEYCODE_DPAD_RIGHT
            ({
                val duration = view.duration
                if (duration > 0) {
                    val step = if (forward) SEEK_STEP_MS else -SEEK_STEP_MS
                    val target = (view.currentPosition + step).coerceIn(0L, duration)
                    view.seekTo(target)
                    PlatformToast.show(formatPosition(target) + " / " + formatPosition(duration))
                }
            })
        }
        else -> return false
    }
    val seeking = event.keyCode == KeyEvent.KEYCODE_DPAD_LEFT || event.keyCode == KeyEvent.KEYCODE_DPAD_RIGHT
    // 快进快退允许长按连发,其余按键只响应第一下。
    if (event.action == KeyEvent.ACTION_DOWN && (seeking || event.repeatCount == 0)) action()
    return true
}

private fun formatPosition(ms: Long): String {
    val total = ms / 1000
    return "%d:%02d:%02d".format(total / 3600, total / 60 % 60, total % 60)
}
