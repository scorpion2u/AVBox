package com.github.avbox.osc.ui.page

import android.content.Context
import android.net.Uri
import android.os.SystemClock
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.github.avbox.osc.api.TmdbPoster
import com.github.avbox.osc.data.BackupArchive
import com.github.avbox.osc.data.BrandAvatar
import com.github.avbox.osc.data.WebDavBackup
import com.github.avbox.osc.util.AppLog
import com.github.avbox.osc.data.settings.SearchSettingsStore
import com.github.avbox.osc.data.settings.UiSettingsStore
import com.github.avbox.osc.util.BootGuard
import com.github.avbox.osc.io.FileUtils
import com.github.avbox.osc.ui.settings.SearchSettingsUi
import com.github.avbox.osc.ui.settings.UiSettingsActions
import com.github.avbox.osc.ui.settings.UiSettingsUi
import com.github.avbox.osc.ui.settings.toUi
import com.github.avbox.osc.ui.settings.uiSettingsActions
import com.github.avbox.osc.util.VodImages
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val CACHE_SIZE_REFRESH_MIN_INTERVAL_MS = 60_000L

data class SettingsState(
    val cacheSizeText: String = "",
)

class SettingsViewModel : ViewModel() {
    private var cacheSizeText: String = ""
    private var cacheSizeRefreshedAt = 0L

    private val _state = mutableStateOf(loadState())

    init {
        refresh()
    }

    val state: State<SettingsState> = _state

    val searchSettings: StateFlow<SearchSettingsUi> = SearchSettingsStore.state
        .map { it.toUi() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, SearchSettingsStore.current.toUi())

    val uiSettings: StateFlow<UiSettingsUi> = UiSettingsStore.state
        .map { it.toUi() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, UiSettingsStore.current.toUi())

    val uiActions: UiSettingsActions = uiSettingsActions()

    private val _avatar = MutableStateFlow<ImageBitmap?>(null)
    val avatar: StateFlow<ImageBitmap?> = _avatar.asStateFlow()

    fun loadAvatar(context: Context) = updateAvatar(context) {}

    fun setAvatar(context: Context, uri: Uri, onFailed: () -> Unit) =
        updateAvatar(context, onFailed) { BrandAvatar.save(it, uri) }

    fun resetAvatar(context: Context) = updateAvatar(context) { BrandAvatar.clear(it) }

    private fun updateAvatar(context: Context, onFailed: () -> Unit = {}, change: (Context) -> Unit) {
        val app = context.applicationContext
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                val changed = runCatching { change(app) }.onFailure { AppLog.e("SettingsViewModel", it) }.isSuccess
                changed to BrandAvatar.load(app)?.asImageBitmap()
            }
            _avatar.value = result.second
            if (!result.first) onFailed()
        }
    }

    fun exportBackup(context: Context, uri: Uri, onDone: (Boolean) -> Unit) {
        val app = context.applicationContext
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    val output = requireNotNull(app.contentResolver.openOutputStream(uri, "wt")) { "no output stream" }
                    output.use { BackupArchive.export(it, app.cacheDir, BrandAvatar.file(app)) }
                }.onFailure { AppLog.e("SettingsViewModel", it) }.isSuccess
            }
            onDone(ok)
        }
    }

    fun importBackup(context: Context, uri: Uri, onDone: (Boolean) -> Unit) {
        val app = context.applicationContext
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    val input = requireNotNull(app.contentResolver.openInputStream(uri)) { "no input stream" }
                    input.use { BackupArchive.restore(it, app.cacheDir, BrandAvatar.file(app)) }
                }.onFailure { AppLog.e("SettingsViewModel", it) }.isSuccess
            }
            onDone(ok)
        }
    }

    fun webDavAccount() = WebDavBackup.savedAccount()

    fun uploadWebDav(context: Context, url: String, user: String, password: String, onDone: (String?) -> Unit) {
        val account = WebDavBackup.Account(url, user, password)
        val app = context.applicationContext
        viewModelScope.launch {
            val error = withContext(Dispatchers.IO) {
                val file = File(app.cacheDir, "webdav-upload.zip")
                runCatching {
                    WebDavBackup.saveAccount(account)
                    file.outputStream().use { BackupArchive.export(it, app.cacheDir, BrandAvatar.file(app)) }
                    WebDavBackup.upload(account, file)
                }.also { file.delete() }.exceptionOrNull()?.let {
                    AppLog.e("SettingsViewModel", it)
                    it.message.orEmpty()
                }
            }
            onDone(error)
        }
    }

    fun restoreWebDav(context: Context, url: String, user: String, password: String, onDone: (String?) -> Unit) {
        val account = WebDavBackup.Account(url, user, password)
        val app = context.applicationContext
        viewModelScope.launch {
            val error = withContext(Dispatchers.IO) {
                val file = File(app.cacheDir, "webdav-download.zip")
                runCatching {
                    WebDavBackup.saveAccount(account)
                    WebDavBackup.download(account, file)
                    file.inputStream().use { BackupArchive.restore(it, app.cacheDir, BrandAvatar.file(app)) }
                }.also { file.delete() }.exceptionOrNull()?.let {
                    AppLog.e("SettingsViewModel", it)
                    it.message.orEmpty()
                }
            }
            onDone(error)
        }
    }

    fun setHistoryNumIndex(index: Int) = SearchSettingsStore.setHistoryNumIndex(index)

    fun refresh() {
        _state.value = loadState()
        refreshCacheSize()
    }

    fun refreshState() {
        _state.value = loadState()
    }

    fun refreshCacheSize() {
        cacheSizeRefreshedAt = SystemClock.elapsedRealtime()
        viewModelScope.launch {
            val text = withContext(Dispatchers.IO) { cacheSizeText() }
            applyCacheSizeText(text)
        }
    }

    fun refreshCacheSizeIfStale() {
        if (SystemClock.elapsedRealtime() - cacheSizeRefreshedAt < CACHE_SIZE_REFRESH_MIN_INTERVAL_MS) return
        refreshCacheSize()
    }

    fun clearCache(onCleared: () -> Unit = {}) {
        viewModelScope.launch {
            val text = withContext(Dispatchers.IO) {
                val spiderJars = FileUtils.spiderJarDir()
                VodImages.resetPicCache()
                VodImages.clearDiskCache()
                FileUtils.clearCache()
                BootGuard.dropJarsUnder(spiderJars.absolutePath)
                TmdbPoster.clearCachedPosters()
                cacheSizeText()
            }
            applyCacheSizeText(text)
            onCleared()
        }
    }

    private fun cacheSizeText(): String =
        FileUtils.formatCacheSize(FileUtils.cacheSize())

    private fun applyCacheSizeText(text: String) {
        if (text != cacheSizeText) {
            cacheSizeText = text
            _state.value = _state.value.copy(cacheSizeText = text)
        }
    }

    private fun loadState(): SettingsState = SettingsState(
        cacheSizeText = cacheSizeText,
    )
}
