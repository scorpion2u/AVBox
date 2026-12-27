package com.github.avbox.osc.ui

import android.content.Context
import android.util.Rational
import android.os.Bundle
import android.os.Build
import android.content.pm.PackageManager
import android.app.PictureInPictureParams
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.net.Uri
import android.os.Looper
import android.view.KeyEvent
import com.github.avbox.osc.BuildConfig
import com.github.avbox.osc.ui.tv.handleTvKey
import android.webkit.WebView
import androidx.activity.compose.setContent
import com.github.avbox.osc.ui.platform.PlatformToast
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.annotation.RequiresApi
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import com.github.avbox.osc.data.settings.PlaybackSettingsStore
import com.github.avbox.osc.R
import com.github.avbox.osc.ui.base.BaseActivity
import com.github.avbox.osc.bean.VodInfo
import com.github.avbox.osc.ui.components.SheetHostScaffold
import com.github.avbox.osc.player.PageHost
import com.github.avbox.osc.player.PlaybackController
import com.github.avbox.osc.player.PlaybackService
import com.github.avbox.osc.player.engine.MediaSources
import com.github.avbox.osc.player.core.PlayState
import com.github.avbox.osc.ui.player.PlayContainer
import com.github.avbox.osc.data.settings.ThemeSettingsStore
import com.github.avbox.osc.data.settings.UiSettingsStore
import com.github.avbox.osc.ui.settings.AppThemeHost
import com.github.avbox.osc.ui.theme.SystemDarkState
import com.github.avbox.osc.util.AppLog
import com.github.avbox.osc.util.PermissionHelper
import com.github.avbox.osc.util.PlayerUtils
import com.github.avbox.osc.util.SpiderStorageNotice
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val SYSBAR_APPEARANCE_REASSERT_DELAY_MS = 400L
private const val PIP_STATE_POLL_MS = 500L

class DetailActivity : BaseActivity(), PageHost {

    private val vm: DetailViewModel by lazy {
        ViewModelProvider(this)[DetailViewModel::class.java]
    }

    var playContainer: PlayContainer? by mutableStateOf<PlayContainer?>(null)
        private set
    private var appliedFullscreen = false
    private var pendingEpisodeSync = false
    private var launchingActivity = false
    private var keptPlayingForPictureInPicture = false
    private var pictureInPictureWatch: Job? = null
    private var videoSizeWatchArmed = false
    private var policyAtFullscreen = Int.MIN_VALUE

    private val localSubtitlePicker = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) playContainer?.onLocalSubtitlePicked(uri.toString())
    }

    override fun launchLocalSubtitlePicker() {
        try {
            SpiderStorageNotice.suppress()
            localSubtitlePicker.launch(arrayOf("*/*"))
        } catch (e: Exception) {
            PlatformToast.show(getString(R.string.toast_file_picker_unavailable))
        }
    }

    override fun shouldRefreshAutoSize(): Boolean = true

    override fun hideSysBar() {
        if (appliedFullscreen) super.hideSysBar()
    }

    override fun keepStatusBarHidden(): Boolean = appliedFullscreen

    private var statusBarIconsLight = false

    fun setStatusBarIconsLight(light: Boolean) {
        if (statusBarIconsLight == light) return
        statusBarIconsLight = light
        applyStatusBarAppearance()
    }

    private fun applyStatusBarAppearance() {
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = statusBarIconsLight
            isAppearanceLightNavigationBars = !ThemeSettingsStore.current.isDark(SystemDarkState.isDark)
        }
    }

    override fun init() {
        enableTransparentEdgeToEdge()
        applyStatusBarAppearance()
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                val container = playContainer
                if (vm.enteringFullscreen.value) {
                    vm.cancelEntrySlide()
                    container?.stopForExitFullscreen()
                    return
                }
                if (vm.exitingFullscreen.value) return
                if (vm.fullScreen.value) {
                    if (container != null && container.onBackPressed()) return
                    val target = vm.onFullScreenToggleRequested(false, playbackFacts())
                    if (target != DetailPlayMode.Inline) {
                        container?.stopForExitFullscreen()
                        container?.hideTipOnUiThread()
                    }
                } else if (vm.playMode.value == DetailPlayMode.Inline) {
                    if (container != null && container.onBackPressed()) return
                    container?.stopForExitFullscreen()
                    vm.collapseInline()
                    container?.hideTipOnUiThread()
                } else {
                    if (vm.backToPreviousTarget()) {
                        pendingEpisodeSync = false
                        return
                    }
                    container?.setPlayTitle(false)
                    container?.setExitingPreview(true)
                    finish()
                }
            }
        })
        vm.initFromIntent(intent)
        findViewById<androidx.compose.ui.platform.ComposeView>(R.id.compose_view).setContent {
            AppThemeHost(manageStatusBarIcons = false) {
                SheetHostScaffold {
                    DetailScreen(activity = this, vm = vm)
                }
            }
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (BuildConfig.IS_TV && handleTvKey(event)) return true
        return super.dispatchKeyEvent(event)
    }

    private fun handleTvKey(event: KeyEvent): Boolean {
        val container = playContainer
        if (vm.fullScreen.value) return container?.handleTvKey(event) ?: false
        // 详情页里没有触屏可点:菜单键 / 播放键进全屏。
        val enter = event.keyCode == KeyEvent.KEYCODE_MENU || event.keyCode == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE
        if (!enter) return false
        if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
            ensurePlaying()
            vm.onFullScreenToggleRequested(true, playbackFacts())
        }
        return true
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingEpisodeSync = false
        vm.resetPlayMode()
        vm.dismissEpisodeSheet()
        playContainer?.cancelCastWait()
        playContainer?.endCastPrepare()
        playContainer?.uiState()?.clearOverlays()
        playContainer?.hideTipOnUiThread()
        vm.pushTargetFromIntent(intent)
    }

    fun ensurePlayContainer(): PlayContainer {
        if (playContainer == null) {
            playContainer = PlayContainer(this).also {
                it.pageHostRef = this
                it.setPreviewMode(true)
                it.fullscreenListener = { vm.onFullScreenToggleRequested(true, playbackFacts()) }
                it.qualitySelectedListener = PlayContainer.OnQualitySelectedListener { position -> vm.onQualitySelectionAccepted(position) }
            }
            syncFullBoxSideEffects()
            syncPictureInPictureButton()
            if (appliedFullscreen) armVideoSizeWatch()
        }
        return requireNotNull(playContainer) { "play container not created" }
    }

    fun preheatWebView() {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            runOnUiThread { preheatWebView() }
            return
        }
        if (!webViewPreheated.compareAndSet(false, true)) return
        val startedAt = System.nanoTime()
        try {
            WebView(this).destroy()
            AppLog.i("echo-webview-prewarm: " + (System.nanoTime() - startedAt) / 1_000_000L + "ms")
        } catch (th: Throwable) {
            AppLog.e("DetailActivity", th)
        }
    }

    fun playbackFacts(): DetailPlaybackFacts = DetailPlaybackFacts(
        landscape = PlayerUtils.isLandscapeNow(this),
    )

    private fun releasePlayContainer() {
        playContainer?.hostDestroy()
        playContainer = null
    }

    override fun context(): Context = this

    override fun isPageAlive(): Boolean = !isFinishing && !isDestroyed

    override fun runOnUi(action: Runnable) {
        if (isPageAlive()) runOnUiThread(action)
    }

    override fun toast(text: CharSequence) {
        PlatformToast.show(text)
    }

    override fun requestNotificationPermission() {
        PermissionHelper.requestNotificationIfNeeded(this)
    }

    override fun onPlaybackLinesExhausted(): Boolean = startDetailFallbackAfterLinesExhausted()

    override fun showEpisodeSheet() {
        if (vm.vodInfo != null) vm.showEpisodeSheet()
    }

    fun playCurrent() {
        val container = ensurePlayContainer()
        container.cancelCastWait()
        container.endCastPrepare()
        container.clearCastAbort()
        val session = vm.preparePlaySession()
        if (session == null) {
            container.clearSourceSwitchTip()
            return
        }
        container.setData(session)
    }

    fun ensurePlaying(): PlayContainer {
        val container = ensurePlayContainer()
        if (!engineOwnsDetailContent()) {
            playCurrent()
        } else {
            container.ensurePlaybackActive()
        }
        return container
    }

    /**
     * 引擎里已经装着内容、但装的是别的影片时（典型场景：在影片 A 的音乐页返回首页，
     * 再打开全新影片 B），不能直接复用，否则音乐页拿到的是 A 的海报与内容。
     */
    private fun engineOwnsDetailContent(): Boolean {
        val playing = PlaybackService.peek()?.controller()?.vod() ?: return false
        val info = vm.vodInfo ?: return false
        return contentMatches(playing, info)
    }

    private fun contentMatches(playing: VodInfo, info: VodInfo): Boolean {
        if (playing.id != info.id) return false
        // 首页复用同一播放器实例时 controller 的 sourceKey 可能取自上次会话，
        // 因此只在本页确实用过该源时才要求源一致，避免把同一影片误判成新内容。
        val expectedSource = vm.firstsourceKey
        return expectedSource.isEmpty()
            || playing.sourceKey == expectedSource
            || vm.sourceKey == expectedSource
    }

    fun openCast() {
        val container = ensurePlayContainer()
        container.cancelCastWait()
        container.beginCastPrepare()
        val session = vm.preparePlaySession()
        if (session == null) {
            container.endCastPrepare()
            PlatformToast.show(getString(R.string.toast_no_cast_url))
            return
        }
        container.setData(session)
        container.beginCastWait()
    }

    fun musicPlaybackDetected(): Boolean {
        if (!UiSettingsStore.current.musicAutoOpenPage) return false
        val container = playContainer ?: return false
        val engine = PlaybackService.peek() ?: return false
        if (engine.isReleased() || engine.attachedPage() !== container) return false
        val state = engine.player().playState
        val accepted = state == PlayState.PREPARING ||
            state == PlayState.PREPARED ||
            state == PlayState.BUFFERING ||
            state == PlayState.BUFFERED ||
            state == PlayState.PLAYING
        return accepted && isAudioContent()
    }

    fun isAudioContent(): Boolean {
        val controller = PlaybackService.peek()?.controller() ?: return false
        val url = controller.webPlayUrl() ?: return false
        return PlaybackController.looksLikeAudioUrl(url) || controller.isAudioOnlyContent()
    }

    fun openMusicPlayer() {
        if (vm.vodInfo == null) {
            PlatformToast.show(getString(R.string.detail_content_not_ready))
            return
        }
        if (isIsoPlayback()) {
            PlatformToast.show(getString(R.string.player_iso_music_unsupported))
            return
        }
        // 先按纯音频启动，避免详情页这一帧就把视频解码器建起来（交接后无法回收）。
        prepareAudioOnlyForMusicPage()
        ensurePlaying()
        if (!handOffToMusicPlayer()) {
            PlatformToast.show(getString(R.string.detail_no_playable_content))
        }
    }

    private fun isIsoPlayback(): Boolean {
        val controller = PlaybackService.peek()?.controller() ?: return false
        if (!engineOwnsDetailContent()) return false
        return MediaSources.isoHeaders(controller.webHeaderMap()) || controller.isIsoEscalated()
    }

    private fun prepareAudioOnlyForMusicPage() {
        PlaybackService.peek()?.controller()?.setMusicAudioOnly(true)
    }

    private fun restoreVideoAfterMusicPage() {
        PlaybackService.peek()?.controller()?.setMusicAudioOnly(false)
    }

    fun handOffToMusicPlayer(): Boolean {
        val container = playContainer ?: run {
            restoreVideoAfterMusicPage()
            return false
        }
        val playing = PlaybackService.peek()?.controller()?.vod()
        if (playing == null) {
            restoreVideoAfterMusicPage()
            return false
        }
        // 引擎里若还装着别的影片，先切到本页内容，避免音乐页显示上一部影片。
        val info = vm.vodInfo
        if (info != null && !contentMatches(playing, info)) {
            AppLog.i("echo-music handoff switch content: " + playing.id + " -> " + info.id)
            restoreVideoAfterMusicPage()
            playCurrent()
        }
        prepareAudioOnlyForMusicPage()
        val keepDetailPage = !isAudioContent()
        container.setExitingPreview(true)
        container.handOverToNextPage()
        MusicPlayerActivity.start(this, vm.firstsourceKey)
        if (keepDetailPage) pendingEpisodeSync = true else finish()
        return true
    }

    private fun syncEpisodeAfterMusicPage() {
        if (!pendingEpisodeSync) return
        pendingEpisodeSync = false
        vm.syncEpisodeAfterMusicReturn()
    }

    private fun enteredFromInline(): Boolean = vm.fullscreenOrigin.value == DetailPlayMode.Inline

    fun applyFullscreen(full: Boolean) {
        if (appliedFullscreen != full) {
            appliedFullscreen = full
            if (full) {
                restoreVideoSizeIfNeeded()
                if (enteredFromInline()) enterFullscreenFromInline() else enterFullscreenFromDetail()
            } else {
                exitFullscreen()
            }
        }
        syncFullBoxSideEffects()
    }

    private fun enterFullscreenFromDetail() {
        val policy = orientationPolicyValue()
        policyAtFullscreen = policy
        requestedOrientation = policy
        armVideoSizeWatch()
        hideSysBar()
    }

    private fun enterFullscreenFromInline() {
        val container = playContainer
        val knownLandscape = container != null &&
            container.isPlaybackReady() &&
            container.hasVideoSize() &&
            !container.isPortraitVideo()
        val policy = if (knownLandscape) {
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        } else {
            orientationPolicyValue()
        }
        policyAtFullscreen = policy
        requestedOrientation = policy
        vm.markRotationPending(
            policy == ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE && !PlayerUtils.isLandscapeNow(this),
        )
        armVideoSizeWatch()
        hideSysBar()
    }

    private fun exitFullscreen() {
        val policy = orientationPolicyValue()
        policyAtFullscreen = policy
        requestedOrientation = policy
        videoSizeWatchArmed = false
        playContainer?.videoSizeReadyListener = null
        playContainer?.playbackReadyListener = null
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.show(WindowInsetsCompat.Type.navigationBars())
        applyHideStatusBarPref()
        applyStatusBarAppearance()
        window.decorView.postDelayed({
            if (!isFinishing && !isDestroyed) applyStatusBarAppearance()
        }, SYSBAR_APPEARANCE_REASSERT_DELAY_MS)
    }

    private fun restoreVideoSizeIfNeeded() {
        val container = playContainer ?: return
        if (!container.hasVideoSize() && container.isPlaybackReady()) container.restoreVideoSize()
    }

    private fun armVideoSizeWatch() {
        val container = playContainer ?: return
        val inline = enteredFromInline()
        restoreVideoSizeIfNeeded()
        if (container.hasVideoSize() && (!inline || container.isPlaybackReady())) {
            applyVideoOrientation(container.isPortraitVideo())
            if (!inline) return
        }
        if (videoSizeWatchArmed) return
        videoSizeWatchArmed = true
        container.videoSizeReadyListener = { portraitVideo -> onVideoSizeReady(portraitVideo) }
        if (inline && !container.isPlaybackReady()) {
            container.playbackReadyListener = { onPlaybackReady() }
        }
    }

    private fun onVideoSizeReady(portraitVideo: Boolean) {
        if (!videoSizeWatchArmed) return
        videoSizeWatchArmed = false
        playContainer?.videoSizeReadyListener = null
        if (requestedOrientation != policyAtFullscreen) return
        val container = playContainer ?: return
        if (enteredFromInline() && !container.isPlaybackReady()) {
            container.playbackReadyListener = { onPlaybackReady() }
            return
        }
        applyVideoOrientation(portraitVideo)
    }

    private fun onPlaybackReady() {
        val container = playContainer ?: return
        container.playbackReadyListener = null
        if (!appliedFullscreen) return
        restoreVideoSizeIfNeeded()
        if (!container.hasVideoSize()) return
        if (requestedOrientation != policyAtFullscreen) return
        applyVideoOrientation(container.isPortraitVideo())
    }

    private fun applyVideoOrientation(portraitVideo: Boolean) {
        if (!appliedFullscreen) return
        if (!enteredFromInline()) {
            if (portraitVideo) return
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            return
        }
        val policy = if (portraitVideo) {
            orientationPolicyValue()
        } else {
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        }
        policyAtFullscreen = policy
        requestedOrientation = policy
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        val rotationPending = vm.rotating.value && enteredFromInline()
        settleRotationAfterExit()
        if (rotationPending && vm.enteringFullscreen.value) vm.onEntrySlideFinished()
    }

    fun settleRotationAfterExit() {
        if (!vm.rotating.value) return
        vm.settleRotation()
        syncFullBoxSideEffects()
    }

    fun setPlayerTouchBlocked(blocked: Boolean) {
        playContainer?.touchBlocked = blocked
    }

    fun isFullBox(): Boolean {
        val landNow = PlayerUtils.isLandscapeNow(this)
        return DetailFullScreenFrame.playerFullScreen(vm.rotating.value, vm.fullScreen.value, landNow)
    }

    fun applyPlayMode() {
        syncFullBoxSideEffects()
    }

    private fun syncFullBoxSideEffects() {
        val enteringInline = vm.enteringFullscreen.value && enteredFromInline()
        val inline = enteringInline || (!isFullBox() && (
            vm.playMode.value == DetailPlayMode.Inline ||
                vm.fullscreenOrigin.value == DetailPlayMode.Inline
            ))
        playContainer?.setPreviewMode(!isFullBox() && !inline)
        playContainer?.setInlineMode(inline)
    }

    fun startDetailFallbackAfterLinesExhausted(): Boolean = vm.startFallbackAfterLinesExhausted()

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        enterPictureInPictureIfPlaying()
    }

    override fun startActivityForResult(intent: Intent, requestCode: Int, options: Bundle?) {
        launchingActivity = true
        super.startActivityForResult(intent, requestCode, options)
    }

    private fun pictureInPictureAllowed(): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            PlaybackSettingsStore.current.pictureInPicture &&
            packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)

    private fun syncPictureInPictureButton() {
        playContainer?.setPictureInPictureAvailable(pictureInPictureAllowed())
    }

    /** 主页键:只在全屏且正在播放时自动进画中画。 */
    private fun enterPictureInPictureIfPlaying() {
        if (launchingActivity || !vm.fullScreen.value) return
        if (playContainer?.isVideoPlaying() != true) return
        enterPictureInPicture()
    }

    /** 播放界面上的画中画按钮:暂停状态也允许缩小。 */
    fun enterPictureInPictureFromButton() {
        enterPictureInPicture()
    }

    private fun enterPictureInPicture() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        if (isFinishing || !pictureInPictureAllowed()) return
        val container = playContainer ?: return
        val playing = container.isVideoPlaying()
        container.hideControlsForPictureInPicture()
        try {
            keptPlayingForPictureInPicture = enterPictureInPictureMode(pictureInPictureParams(container, playing))
        } catch (e: IllegalStateException) {
            AppLog.e("DetailActivity", e)
        }
    }

    @RequiresApi(Build.VERSION_CODES.O)
    private fun pictureInPictureParams(container: PlayContainer, playing: Boolean): PictureInPictureParams {
        val ratio = if (container.isPortraitVideo()) Rational(9, 16) else Rational(16, 9)
        return PictureInPictureParams.Builder()
            .setAspectRatio(ratio)
            .setActions(PlaybackService.pictureInPictureActions(this, playing))
            .build()
    }

    /** 画中画期间按实际播放状态刷新按钮图标；切集后画面比例也一并更新。 */
    private fun watchPictureInPictureState() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        pictureInPictureWatch?.cancel()
        pictureInPictureWatch = lifecycleScope.launch {
            var applied: Pair<Boolean, Boolean>? = null
            while (isInPictureInPictureMode) {
                val container = playContainer ?: break
                val state = container.isVideoPlaying() to container.isPortraitVideo()
                if (state != applied) {
                    applied = state
                    try {
                        setPictureInPictureParams(pictureInPictureParams(container, state.first))
                    } catch (e: IllegalStateException) {
                        AppLog.e("DetailActivity", e)
                    }
                }
                delay(PIP_STATE_POLL_MS)
            }
        }
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: Configuration) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        setPlayerTouchBlocked(isInPictureInPictureMode)
        if (isInPictureInPictureMode) {
            playContainer?.hideControlsForPictureInPicture()
            watchPictureInPictureState()
        } else {
            pictureInPictureWatch?.cancel()
        }
    }

    override fun onStop() {
        if (keptPlayingForPictureInPicture) {
            keptPlayingForPictureInPicture = false
            playContainer?.hostPause()
        }
        super.onStop()
    }

    override fun onResume() {
        super.onResume()
        launchingActivity = false
        syncPictureInPictureButton()
        keptPlayingForPictureInPicture = false
        applyStatusBarAppearance()
        playContainer?.hostResume()
        if (PlaybackService.peek()?.controller()?.consumeMusicLifecyclePaused() == true) {
            playContainer?.ensurePlaybackActive()
        }
        syncEpisodeAfterMusicPage()
        val container = playContainer ?: return
        vm.applyPlaybackEntry(
            DetailPlaybackEntry.MusicReturn,
            resumable = container.hasClaimedPlayback() && !container.ownsEngineContent() && container.isPlaybackActive(),
        )
    }

    override fun onPause() {
        if (!keptPlayingForPictureInPicture) playContainer?.hostPause()
        super.onPause()
    }

    override fun onDestroy() {
        playContainer?.playbackReadyListener = null
        playContainer?.videoSizeReadyListener = null
        playContainer?.cancelCastWait()
        releasePlayContainer()
        vm.destroyEngine()
        super.onDestroy()
    }

    companion object {
        private val webViewPreheated = AtomicBoolean(false)
    }
}
