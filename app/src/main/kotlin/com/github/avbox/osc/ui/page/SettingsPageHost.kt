package com.github.avbox.osc.ui.page

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.github.avbox.osc.R
import com.github.avbox.osc.ui.ConfigManageActivity
import com.github.avbox.osc.ui.PageRoute
import com.github.avbox.osc.ui.platform.DohOptions
import com.github.avbox.osc.ui.platform.PlatformNavigator
import com.github.avbox.osc.ui.platform.PlatformToast
import com.github.avbox.osc.ui.settings.SettingsLinks
import com.github.avbox.osc.util.DefaultConfig
import com.github.avbox.osc.util.HistoryHelper
import com.github.avbox.osc.util.SpiderStorageNotice
import com.github.avbox.osc.util.restartApp
import com.github.avbox.shared.ui.resources.Res
import com.github.avbox.shared.ui.resources.common_off
import com.github.avbox.shared.ui.resources.settings_history_limit_value
import com.github.avbox.shared.ui.resources.toast_avatar_failed
import com.github.avbox.shared.ui.resources.toast_backup_export_failed
import com.github.avbox.shared.ui.resources.toast_backup_exported
import com.github.avbox.shared.ui.resources.toast_backup_import_failed
import com.github.avbox.shared.ui.resources.toast_webdav_failed
import com.github.avbox.shared.ui.resources.toast_webdav_uploaded
import com.github.avbox.shared.ui.resources.toast_webdav_working
import org.jetbrains.compose.resources.stringResource

@Composable
fun SettingsPageHost(contentPadding: PaddingValues = PaddingValues(0.dp)) {
    val vm: SettingsViewModel = viewModel()
    val state by vm.state
    val searchSettings by vm.searchSettings.collectAsStateWithLifecycle()
    val ui by vm.uiSettings.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val avatar by vm.avatar.collectAsStateWithLifecycle()
    val versionName = remember { DefaultConfig.appVersionName(context) ?: "" }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        vm.refreshState()
        vm.refreshCacheSizeIfStale()
        vm.loadAvatar(context)
    }

    val offLabel = stringResource(Res.string.common_off)
    val dohOptions = remember(offLabel) {
        DohOptions.provider().mapIndexed { index, name -> if (index == 0) offLabel else name }
    }
    val noAppForLink = context.getString(R.string.toast_no_app_for_link)
    val historyLimitOptions = listOf(0, 1, 2).map {
        stringResource(Res.string.settings_history_limit_value, HistoryHelper.getHisNum(it))
    }
    val historyLimitLabel = stringResource(
        Res.string.settings_history_limit_value,
        HistoryHelper.getHisNum(searchSettings.historyNumIndex),
    )

    val exportDone = stringResource(Res.string.toast_backup_exported)
    val exportFailed = stringResource(Res.string.toast_backup_export_failed)
    val importFailed = stringResource(Res.string.toast_backup_import_failed)
    val noPicker = context.getString(R.string.toast_file_picker_unavailable)
    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) {
            vm.exportBackup(context, uri) { ok -> PlatformToast.show(if (ok) exportDone else exportFailed) }
        }
    }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            vm.importBackup(context, uri) { ok -> if (ok) restartApp(context) else PlatformToast.show(importFailed) }
        }
    }

    val uploadDone = stringResource(Res.string.toast_webdav_uploaded)
    val webDavFailed = stringResource(Res.string.toast_webdav_failed)
    var webDavBusy by remember { mutableStateOf(false) }
    val webDavWorking = stringResource(Res.string.toast_webdav_working)
    fun runWebDav(start: () -> Unit) {
        if (webDavBusy) return
        webDavBusy = true
        PlatformToast.show(webDavWorking)
        start()
    }

    val avatarFailed = stringResource(Res.string.toast_avatar_failed)
    val avatarPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.setAvatar(context, uri) { PlatformToast.show(avatarFailed) }
    }

    val webDavAccount = remember(webDavBusy) { vm.webDavAccount() }

    SettingsPage(
        ui = SettingsPageUi(
            versionName = versionName,
            appIcon = painterResource(R.drawable.ic_launcher_monochrome),
            avatar = avatar,
            cacheSizeText = state.cacheSizeText,
            defaultLoadLive = ui.defaultLoadLive,
            historyLimitLabel = historyLimitLabel,
            historyLimitOptions = historyLimitOptions,
            historyNumIndex = searchSettings.historyNumIndex,
            dohOptions = dohOptions,
            dohIndex = ui.dohIndex,
            webDavUrl = webDavAccount.url,
            webDavUser = webDavAccount.user,
            webDavPassword = webDavAccount.password,
        ),
        actions = SettingsPageActions(
            openConfigManage = { ConfigManageActivity.start(context) },
            openTheme = { PageRoute.THEME_SETTINGS.start(context) },
            openPlaySettings = { PageRoute.PLAY_SETTINGS.start(context) },
            openPreference = { PageRoute.PREFERENCE_SETTINGS.start(context) },
            openGithub = {
                SpiderStorageNotice.suppress()
                if (!PlatformNavigator.openUrl(SettingsLinks.GITHUB_REPO)) {
                    PlatformToast.show(noAppForLink)
                }
            },
            exportBackup = {
                SpiderStorageNotice.suppress()
                runCatching { exporter.launch("Vplay-backup.zip") }.onFailure { PlatformToast.show(noPicker) }
            },
            importBackup = {
                SpiderStorageNotice.suppress()
                runCatching { importer.launch(arrayOf("*/*")) }.onFailure { PlatformToast.show(noPicker) }
            },
            webDavUpload = { url, user, password ->
                runWebDav {
                    vm.uploadWebDav(context, url, user, password) { error ->
                        webDavBusy = false
                        PlatformToast.show(if (error == null) uploadDone else "$webDavFailed $error")
                    }
                }
            },
            webDavRestore = { url, user, password ->
                runWebDav {
                    vm.restoreWebDav(context, url, user, password) { error ->
                        webDavBusy = false
                        if (error == null) restartApp(context) else PlatformToast.show("$webDavFailed $error")
                    }
                }
            },
            pickAvatar = {
                SpiderStorageNotice.suppress()
                runCatching { avatarPicker.launch(arrayOf("image/*")) }.onFailure { PlatformToast.show(noPicker) }
            },
            resetAvatar = { vm.resetAvatar(context) },
            setDefaultLoadLive = vm.uiActions.setDefaultLoadLive,
            setHistoryLimit = vm::setHistoryNumIndex,
            setDohIndex = vm.uiActions.setDohIndex,
            clearCache = { onCleared -> vm.clearCache(onCleared) },
        ),
        contentPadding = contentPadding,
    )
}
