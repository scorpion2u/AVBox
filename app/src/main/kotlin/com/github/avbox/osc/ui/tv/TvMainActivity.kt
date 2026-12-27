package com.github.avbox.osc.ui.tv

import android.os.Build
import androidx.compose.ui.platform.ComposeView
import com.github.avbox.osc.R
import com.github.avbox.osc.player.PlaybackService
import com.github.avbox.osc.ui.base.BaseActivity
import com.github.avbox.osc.ui.components.SheetHostScaffold
import com.github.avbox.osc.ui.settings.AppThemeHost
import com.github.avbox.osc.util.PermissionHelper

private const val PREWARM_ON_RESUME_DELAY_MS = 2000L

class TvMainActivity : BaseActivity() {

    override fun shouldRefreshAutoSize(): Boolean = true

    override fun onResume() {
        super.onResume()
        PlaybackService.prewarm(this, PREWARM_ON_RESUME_DELAY_MS)
    }

    override fun init() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R && !PermissionHelper.isStorageGranted(this)) {
            PermissionHelper.requestStorage(this) { _, _ -> }
        }
        findViewById<ComposeView>(R.id.compose_view).setContent {
            AppThemeHost {
                SheetHostScaffold {
                    TvMainScreen()
                }
            }
        }
    }
}
