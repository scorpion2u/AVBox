package com.github.avbox.osc.ui.page

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.unit.dp
import com.github.avbox.osc.ui.theme.LocalNeumorphic
import com.github.avbox.osc.ui.theme.cardContainer
import com.github.avbox.osc.ui.theme.neumorphicInset
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.github.avbox.osc.ui.components.SettingsCard
import com.github.avbox.osc.ui.components.SettingsCardPosition
import com.github.avbox.osc.ui.components.SettingsGroup
import com.github.avbox.osc.ui.components.SettingsRow
import com.github.avbox.shared.ui.resources.*
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

private class SearchEntry(val title: String, val section: String, val open: () -> Unit)

@Composable
internal fun SettingsSearchField(query: String, onQueryChange: (String) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val textStyle = MaterialTheme.typography.bodyLarge.copy(color = scheme.onSurface)
    BasicTextField(
        value = query,
        onValueChange = onQueryChange,
        singleLine = true,
        textStyle = textStyle,
        cursorBrush = SolidColor(scheme.primary),
        modifier = Modifier.fillMaxWidth(),
        decorationBox = { innerTextField ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(SearchFieldHeight)
                    .clip(SearchFieldShape)
                    .background(if (LocalNeumorphic.current.enabled) scheme.surface else scheme.cardContainer)
                    .neumorphicInset(SearchFieldShape)
                    .padding(start = 18.dp, end = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Filled.Search,
                    contentDescription = null,
                    tint = scheme.onSurfaceVariant,
                )
                Box(modifier = Modifier.weight(1f).padding(start = 12.dp)) {
                    if (query.isEmpty()) {
                        Text(
                            text = stringResource(Res.string.settings_search_hint),
                            style = textStyle,
                            color = scheme.onSurfaceVariant,
                        )
                    }
                    innerTextField()
                }
                if (query.isNotEmpty()) {
                    TextButton(onClick = { onQueryChange("") }) {
                        Text(stringResource(Res.string.common_cancel))
                    }
                }
            }
        },
    )
}

private val SearchFieldHeight = 52.dp

private val SearchFieldShape = RoundedCornerShape(26.dp)

/** 搜索结果:点子页面里的项会打开对应子页面;点本页的项则收起搜索回到完整列表。 */
@Composable
internal fun SettingsSearchResults(
    query: String,
    actions: SettingsPageActions,
    showLive: Boolean,
    onShowAll: () -> Unit,
) {
    val entries = searchEntries(actions, showLive, onShowAll)
    val keyword = query.trim()
    val matches = entries.filter {
        it.title.contains(keyword, ignoreCase = true) || it.section.contains(keyword, ignoreCase = true)
    }
    if (matches.isEmpty()) {
        Text(
            text = stringResource(Res.string.settings_search_empty),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        return
    }
    SettingsGroup(title = null) {
        matches.forEachIndexed { index, entry ->
            val position = when (index) {
                0 -> SettingsCardPosition.FIRST
                matches.lastIndex -> SettingsCardPosition.LAST
                else -> SettingsCardPosition.MIDDLE
            }
            SettingsCard(position) {
                SettingsRow(
                    title = entry.title,
                    subtitle = entry.section,
                    iconRes = Res.drawable.ic_settings_preference,
                    onClick = entry.open,
                )
            }
        }
    }
}

@Composable
private fun group(section: String, open: () -> Unit, vararg titles: StringResource): List<SearchEntry> =
    titles.map { SearchEntry(stringResource(it), section, open) }

@Composable
private fun searchEntries(
    actions: SettingsPageActions,
    showLive: Boolean,
    onShowAll: () -> Unit,
): List<SearchEntry> {
    val mine = stringResource(Res.string.tab_mine)
    val theme = stringResource(Res.string.settings_theme)
    val play = stringResource(Res.string.settings_play)
    val preference = stringResource(Res.string.settings_preference_title)

    return buildList {
        addAll(group(mine, actions.openConfigManage, Res.string.settings_config_manage))
        addAll(group(mine, actions.openTheme, Res.string.settings_theme))
        addAll(group(mine, actions.openPlaySettings, Res.string.settings_play))
        addAll(group(mine, actions.openPreference, Res.string.settings_preference_title))
        if (showLive) addAll(group(mine, onShowAll, Res.string.settings_default_page))
        addAll(group(mine, onShowAll, Res.string.settings_history_limit, Res.string.settings_clear_cache))
        add(SearchEntry("DOH", mine, onShowAll))
        if (actions.exportBackup != null && actions.importBackup != null) {
            addAll(group(mine, onShowAll, Res.string.settings_backup_export, Res.string.settings_backup_import))
            if (actions.webDavUpload != null) addAll(group(mine, onShowAll, Res.string.settings_webdav))
        }
        addAll(group(mine, onShowAll, Res.string.settings_about))
        addAll(group(mine, actions.openGithub, Res.string.settings_github))
        addAll(
            group(
                theme,
                actions.openTheme,
                Res.string.theme_color,
                Res.string.theme_pure_black,
                Res.string.theme_app_effects,
                Res.string.theme_nav_bar,
                Res.string.theme_app_controls,
            ),
        )
        addAll(
            group(
                play,
                actions.openPlaySettings,
                Res.string.settings_play_kernel,
                Res.string.settings_play_render,
                Res.string.settings_play_scale,
                Res.string.settings_play_decode,
                Res.string.settings_play_anime4k,
                Res.string.settings_play_kernel_prewarm,
                Res.string.settings_play_tunnel,
                Res.string.settings_play_prefer_aac,
                Res.string.settings_play_pip,
                Res.string.settings_music_page,
                Res.string.preload_next_episode,
                Res.string.preload_duration,
                Res.string.preload_play_cache,
                Res.string.preload_cache_size,
            ),
        )
        addAll(
            group(
                preference,
                actions.openPreference,
                Res.string.settings_detail_play,
                Res.string.settings_history_merge,
                Res.string.settings_incognito,
                Res.string.settings_hide_status_bar,
                Res.string.settings_gesture_disable,
                Res.string.settings_nav_animation_disable,
                Res.string.settings_nav_live_hidden,
                Res.string.settings_nav_following_hidden,
                Res.string.settings_auto_switch_line,
                Res.string.settings_danmu_switch,
                Res.string.settings_danmu_api,
                Res.string.settings_long_press_speed,
                Res.string.settings_buffer_time,
                Res.string.settings_search_threads,
                Res.string.settings_collect_columns,
            ),
        )
    }
}
