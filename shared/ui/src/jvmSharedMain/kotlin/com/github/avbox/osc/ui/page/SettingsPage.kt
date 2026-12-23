package com.github.avbox.osc.ui.page

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.github.avbox.osc.ui.components.AVBoxAlertDialog
import com.github.avbox.osc.ui.components.AVBoxBottomSheet
import com.github.avbox.osc.ui.components.AppTopBarScaffold
import com.github.avbox.osc.ui.components.LocalSheetDismissThen
import com.github.avbox.osc.ui.components.SettingsCard
import com.github.avbox.osc.ui.components.SettingsCardPosition
import com.github.avbox.osc.ui.components.SettingsGroup
import com.github.avbox.osc.ui.components.SettingsOptionMenuRow
import com.github.avbox.osc.ui.components.SettingsRow
import com.github.avbox.osc.ui.platform.PlatformToast
import com.github.avbox.osc.ui.platform.appBadgeShape
import com.github.avbox.osc.ui.theme.neumorphic
import com.github.avbox.shared.ui.resources.*
import org.jetbrains.compose.resources.stringResource

@Stable
data class SettingsPageUi(
    val versionName: String = "",
    val appIcon: Painter? = null,
    val avatar: ImageBitmap? = null,
    val avatar: ImageBitmap? = null,
    val cacheSizeText: String = "",
    val defaultLoadLive: Boolean = false,
    val historyLimitLabel: String = "",
    val historyLimitOptions: List<String> = emptyList(),
    val historyNumIndex: Int = 0,
    val dohOptions: List<String> = emptyList(),
    val dohIndex: Int = 0,
    val webDavUrl: String = "",
    val webDavUser: String = "",
    val webDavPassword: String = "",
)

@Immutable
data class SettingsPageActions(
    val openConfigManage: () -> Unit,
    val openTheme: () -> Unit,
    val openPlaySettings: () -> Unit,
    val openPreference: () -> Unit,
    val openLogs: (() -> Unit)? = null,
    val openGithub: () -> Unit,
    val exportBackup: (() -> Unit)? = null,
    val importBackup: (() -> Unit)? = null,
    val pickAvatar: (() -> Unit)? = null,
    val resetAvatar: (() -> Unit)? = null,
    val webDavUpload: ((url: String, user: String, password: String) -> Unit)? = null,
    val webDavRestore: ((url: String, user: String, password: String) -> Unit)? = null,
    val pickAvatar: (() -> Unit)? = null,
    val resetAvatar: (() -> Unit)? = null,
    val setDefaultLoadLive: (Boolean) -> Unit,
    val setHistoryLimit: (Int) -> Unit,
    val setDohIndex: (Int) -> Unit,
    val clearCache: (onCleared: () -> Unit) -> Unit,
)

@Composable
fun SettingsPage(
    ui: SettingsPageUi,
    actions: SettingsPageActions,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    showLive: Boolean = true,
) {
    val navStart = contentPadding.calculateStartPadding(LocalLayoutDirection.current)
    val navBottom = contentPadding.calculateBottomPadding()
    val openLogs = actions.openLogs
    var aboutSheet by remember { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    val cacheClearedText = stringResource(Res.string.toast_cache_cleared)

    val listState = rememberScrollState()

    AppTopBarScaffold(
        topBarStartInset = navStart,
        titleContent = {
            Text(
                text = stringResource(Res.string.tab_mine),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
        },
    ) { topPad, _ ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(listState)
                .padding(horizontal = 16.dp)
                .padding(start = navStart, bottom = 8.dp + navBottom),
            verticalArrangement = Arrangement.spacedBy(28.dp),
        ) {
            Spacer(Modifier.height(topPad - 20.dp))

            SettingsSearchField(searchQuery) { searchQuery = it }

            if (searchQuery.isNotBlank()) {
                SettingsSearchResults(searchQuery, actions, showLive) { searchQuery = "" }
                return@Column
            }

            AppInfoHeaderCard(ui = ui, actions = actions)

            SettingsGroup(title = null) {
                SettingsCard(SettingsCardPosition.FIRST) {
                    SettingsRow(
                        title = stringResource(Res.string.settings_config_manage),
                        subtitle = stringResource(Res.string.settings_config_manage_subtitle),
                        iconRes = Res.drawable.ic_settings_api,
                        onClick = actions.openConfigManage,
                    )
                }
                SettingsCard(SettingsCardPosition.MIDDLE) {
                    SettingsRow(
                        title = stringResource(Res.string.settings_theme),
                        subtitle = stringResource(Res.string.settings_theme_subtitle),
                        iconRes = Res.drawable.ic_settings_theme,
                        onClick = actions.openTheme,
                    )
                }
                SettingsCard(SettingsCardPosition.MIDDLE) {
                    SettingsRow(
                        title = stringResource(Res.string.settings_play),
                        subtitle = stringResource(Res.string.settings_play_subtitle),
                        iconRes = Res.drawable.ic_settings_play,
                        onClick = actions.openPlaySettings,
                    )
                }
                SettingsCard(if (openLogs != null) SettingsCardPosition.MIDDLE else SettingsCardPosition.LAST) {
                    SettingsRow(
                        title = stringResource(Res.string.settings_preference_title),
                        subtitle = stringResource(Res.string.settings_preference_subtitle),
                        iconRes = Res.drawable.ic_settings_preference,
                        onClick = actions.openPreference,
                    )
                }
                if (openLogs != null) {
                    SettingsCard(SettingsCardPosition.LAST) {
                        SettingsRow(
                            title = stringResource(Res.string.settings_logs_title),
                            subtitle = stringResource(Res.string.settings_logs_subtitle),
                            iconRes = Res.drawable.ic_tab_log,
                            onClick = openLogs,
                        )
                    }
                }
            }

            SettingsGroup(title = null) {
                if (showLive) {
                    SettingsCard(SettingsCardPosition.FIRST) {
                        SettingsOptionMenuRow(
                            title = stringResource(Res.string.settings_default_page),
                            subtitle = stringResource(Res.string.settings_default_page_subtitle),
                            iconRes = Res.drawable.ic_settings_start,
                            valueText = stringResource(
                                if (ui.defaultLoadLive) Res.string.common_live else Res.string.common_vod,
                            ),
                            options = listOf(
                                stringResource(Res.string.common_vod),
                                stringResource(Res.string.common_live),
                            ),
                            selectedIndex = if (ui.defaultLoadLive) 1 else 0,
                            onSelect = { idx -> actions.setDefaultLoadLive(idx == 1) },
                        )
                    }
                }
                SettingsCard(if (showLive) SettingsCardPosition.MIDDLE else SettingsCardPosition.FIRST) {
                    SettingsOptionMenuRow(
                        title = stringResource(Res.string.settings_history_limit),
                        subtitle = stringResource(Res.string.settings_history_limit_subtitle),
                        iconRes = Res.drawable.ic_settings_history,
                        valueText = ui.historyLimitLabel,
                        options = ui.historyLimitOptions,
                        selectedIndex = ui.historyNumIndex,
                        onSelect = actions.setHistoryLimit,
                    )
                }
                SettingsCard(SettingsCardPosition.MIDDLE) {
                    var showClearCacheDialog by rememberSaveable { mutableStateOf(false) }
                    SettingsRow(
                        title = stringResource(Res.string.settings_clear_cache),
                        subtitle = stringResource(Res.string.settings_clear_cache_subtitle),
                        iconRes = Res.drawable.ic_delete,
                        valueText = ui.cacheSizeText,
                        onClick = { showClearCacheDialog = true },
                    )
                    if (showClearCacheDialog) {
                        val dismissThen = LocalSheetDismissThen.current
                        AVBoxAlertDialog(
                            onDismissRequest = { showClearCacheDialog = false },
                            title = { Text(stringResource(Res.string.settings_clear_cache)) },
                            text = { Text(stringResource(Res.string.settings_clear_cache_confirm_text)) },
                            dismissButton = {
                                TextButton(onClick = { showClearCacheDialog = false }) {
                                    Text(stringResource(Res.string.common_cancel))
                                }
                            },
                            confirmButton = {
                                TextButton(onClick = {
                                    showClearCacheDialog = false
                                    dismissThen {
                                        actions.clearCache {
                                            PlatformToast.show(cacheClearedText, true)
                                        }
                                    }
                                }) {
                                    Text(stringResource(Res.string.common_confirm))
                                }
                            },
                        )
                    }
                }
                SettingsCard(SettingsCardPosition.LAST) {
                    SettingsOptionMenuRow(
                        title = "DOH",
                        subtitle = stringResource(Res.string.settings_doh_subtitle),
                        iconRes = Res.drawable.ic_settings_doh,
                        valueText = ui.dohOptions.getOrNull(ui.dohIndex) ?: stringResource(Res.string.common_off),
                        options = ui.dohOptions,
                        selectedIndex = ui.dohIndex,
                        onSelect = actions.setDohIndex,
                    )
                }
            }

            val exportBackup = actions.exportBackup
            val importBackup = actions.importBackup
            if (exportBackup != null && importBackup != null) {
                BackupGroup(ui, actions, exportBackup, importBackup)
            }

            SettingsGroup(title = null) {
                SettingsCard(SettingsCardPosition.FIRST) {
                    SettingsRow(
                        title = stringResource(Res.string.settings_about),
                        subtitle = stringResource(Res.string.settings_about_subtitle),
                        iconRes = Res.drawable.ic_settings_about,
                        onClick = { aboutSheet = true },
                    )
                }

                SettingsCard(SettingsCardPosition.LAST) {
                    SettingsRow(
                        title = stringResource(Res.string.settings_github),
                        subtitle = stringResource(Res.string.settings_github_subtitle),
                        iconRes = Res.drawable.ic_settings_github,
                        onClick = actions.openGithub,
                    )
                }
            }
        }
    }

    if (aboutSheet) {
        AboutSheet(versionName = ui.versionName, onDismiss = { aboutSheet = false })
    }
}

@Composable
private fun BackupGroup(
    ui: SettingsPageUi,
    actions: SettingsPageActions,
    exportBackup: () -> Unit,
    importBackup: () -> Unit,
) {
    var showImportDialog by rememberSaveable { mutableStateOf(false) }
    var showWebDavDialog by rememberSaveable { mutableStateOf(false) }
    val upload = actions.webDavUpload
    val restore = actions.webDavRestore
    SettingsGroup(title = null) {
        SettingsCard(SettingsCardPosition.FIRST) {
            SettingsRow(
                title = stringResource(Res.string.settings_backup_export),
                subtitle = stringResource(Res.string.settings_backup_export_subtitle),
                iconRes = Res.drawable.ic_settings_history,
                onClick = exportBackup,
            )
        }
        SettingsCard(if (upload == null) SettingsCardPosition.LAST else SettingsCardPosition.MIDDLE) {
            SettingsRow(
                title = stringResource(Res.string.settings_backup_import),
                subtitle = stringResource(Res.string.settings_backup_import_subtitle),
                iconRes = Res.drawable.ic_settings_history,
                onClick = { showImportDialog = true },
            )
            if (showImportDialog) {
                AVBoxAlertDialog(
                    onDismissRequest = { showImportDialog = false },
                    title = { Text(stringResource(Res.string.settings_backup_import)) },
                    text = { Text(stringResource(Res.string.settings_backup_import_confirm)) },
                    dismissButton = {
                        TextButton(onClick = { showImportDialog = false }) {
                            Text(stringResource(Res.string.common_cancel))
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = {
                            showImportDialog = false
                            importBackup()
                        }) {
                            Text(stringResource(Res.string.common_confirm))
                        }
                    },
                )
            }
        }
        if (upload != null && restore != null) {
            SettingsCard(SettingsCardPosition.LAST) {
                SettingsRow(
                    title = stringResource(Res.string.settings_webdav),
                    subtitle = stringResource(Res.string.settings_webdav_subtitle),
                    iconRes = Res.drawable.ic_settings_history,
                    onClick = { showWebDavDialog = true },
                )
                if (showWebDavDialog) {
                    WebDavDialog(ui, upload, restore) { showWebDavDialog = false }
                }
            }
        }
    }
}

@Composable
private fun WebDavDialog(
    ui: SettingsPageUi,
    upload: (String, String, String) -> Unit,
    restore: (String, String, String) -> Unit,
    onDismiss: () -> Unit,
) {
    var url by rememberSaveable { mutableStateOf(ui.webDavUrl) }
    var user by rememberSaveable { mutableStateOf(ui.webDavUser) }
    var password by remember { mutableStateOf(ui.webDavPassword) }
    var confirmRestore by rememberSaveable { mutableStateOf(false) }
    val filled = url.isNotBlank() && user.isNotBlank() && password.isNotBlank()
    AVBoxAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(Res.string.settings_webdav)) },
        text = {
            if (confirmRestore) {
                Text(stringResource(Res.string.settings_backup_import_confirm))
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = url,
                        onValueChange = { url = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text(stringResource(Res.string.webdav_url)) },
                        placeholder = { Text("https://dav.jianguoyun.com/dav/") },
                    )
                    OutlinedTextField(
                        value = user,
                        onValueChange = { user = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text(stringResource(Res.string.webdav_user)) },
                    )
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text(stringResource(Res.string.webdav_password)) },
                        visualTransformation = PasswordVisualTransformation(),
                    )
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(Res.string.common_cancel)) }
        },
        confirmButton = {
            if (confirmRestore) {
                TextButton(onClick = {
                    onDismiss()
                    restore(url.trim(), user.trim(), password)
                }) { Text(stringResource(Res.string.common_confirm)) }
            } else {
                Row {
                    TextButton(enabled = filled, onClick = { confirmRestore = true }) {
                        Text(stringResource(Res.string.webdav_restore))
                    }
                    TextButton(enabled = filled, onClick = {
                        onDismiss()
                        upload(url.trim(), user.trim(), password)
                    }) { Text(stringResource(Res.string.webdav_upload)) }
                }
            }
        },
    )
}

@Composable
private fun AboutSheet(versionName: String, onDismiss: () -> Unit) {
    AVBoxBottomSheet(
        onDismissRequest = onDismiss,
        title = stringResource(Res.string.settings_about),
        modifier = Modifier.fillMaxHeight(AboutSheetHeightFraction),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 16.dp),
        ) {
            if (versionName.isNotEmpty()) {
                Text(
                    text = stringResource(Res.string.settings_about_version, versionName),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = stringResource(Res.string.settings_about_disclaimer),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}

private const val AboutSheetHeightFraction = 0.6f

private val HeaderCardShape = RoundedCornerShape(32.dp)

private val AppBadgeSize = 76.dp

private const val AppIconGlyphScale = 1.26f

@Composable
private fun AppInfoHeaderCard(ui: SettingsPageUi, actions: SettingsPageActions) {
    val appIcon = ui.appIcon
    val avatar = ui.avatar
    val pickAvatar = actions.pickAvatar
    var showAvatarDialog by rememberSaveable { mutableStateOf(false) }
    if (showAvatarDialog) {
        AVBoxAlertDialog(
            onDismissRequest = { showAvatarDialog = false },
            title = { Text(stringResource(Res.string.settings_avatar_title)) },
            text = { Text(stringResource(Res.string.settings_avatar_message)) },
            dismissButton = {
                TextButton(onClick = {
                    showAvatarDialog = false
                    actions.resetAvatar?.invoke()
                }) {
                    Text(stringResource(Res.string.settings_avatar_reset))
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    showAvatarDialog = false
                    pickAvatar?.invoke()
                }) {
                    Text(stringResource(Res.string.settings_avatar_change))
                }
            },
        )
    }
    val scheme = MaterialTheme.colorScheme
    val contentColor = scheme.onPrimaryContainer
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .neumorphic(HeaderCardShape)
            .clip(HeaderCardShape)
            .background(scheme.primaryContainer)
            .padding(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(AppBadgeSize)
                    .clip(appBadgeShape())
                    .background(scheme.surfaceBright)
                    .clickable(enabled = pickAvatar != null) {
                        if (avatar == null) pickAvatar?.invoke() else showAvatarDialog = true
                    },
                contentAlignment = Alignment.Center,
            ) {
                if (avatar != null) {
                    Image(
                        bitmap = avatar,
                        contentDescription = stringResource(Res.string.settings_avatar_title),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(AppBadgeSize),
                    )
                } else if (appIcon != null) {
                    Icon(
                        painter = appIcon,
                        contentDescription = null,
                        tint = contentColor,
                        modifier = Modifier
                            .size(AppBadgeSize)
                            .scale(AppIconGlyphScale),
                    )
                }
            }
            Spacer(Modifier.width(20.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Vplay",
                    style = MaterialTheme.typography.headlineMedium,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = contentColor,
                )
                Text(
                    text = stringResource(Res.string.settings_app_tagline),
                    style = MaterialTheme.typography.bodyMedium,
                    color = contentColor.copy(alpha = 0.75f),
                )
            }
        }
    }
}

@Composable
fun TextEditDialog(
    title: String,
    initialText: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var text by rememberSaveable { mutableStateOf(initialText) }
    AVBoxAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                placeholder = { Text(stringResource(Res.string.dialog_api_url_hint)) },
            )
        },
        confirmButton = {
            val dismissThen = LocalSheetDismissThen.current
            TextButton(onClick = { dismissThen { onConfirm(text.trim()) } }) {
                Text(stringResource(Res.string.common_confirm))
            }
        },
    )
}
