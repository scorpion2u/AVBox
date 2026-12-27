package com.github.avbox.osc.ui.tv

import android.app.Activity
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.github.avbox.osc.R
import com.github.avbox.osc.boot.AppBootstrap
import com.github.avbox.osc.server.ControlManager
import com.github.avbox.osc.ui.LivePlayActivity
import com.github.avbox.osc.ui.PageRoute
import com.github.avbox.osc.ui.page.BootErrorDialog
import com.github.avbox.osc.ui.page.FollowingPageHost
import com.github.avbox.osc.ui.page.HomeViewModel
import com.github.avbox.osc.ui.page.RecordsPageHost
import com.github.avbox.osc.ui.page.SettingsPageHost
import com.github.avbox.osc.ui.platform.PlatformBackHandler
import com.github.avbox.osc.ui.platform.PlatformToast
import com.github.avbox.osc.util.ActivityStack
import com.github.avbox.shared.ui.resources.*
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

private enum class TvSection(val labelRes: StringResource) {
    HOME(Res.string.tab_home),
    RECORDS(Res.string.tab_records),
    FOLLOWING(Res.string.tab_following),
    SETTINGS(Res.string.tab_mine),
}

@Composable
fun TvMainScreen() {
    LaunchedEffect(Unit) { AppBootstrap.start() }
    val boot by AppBootstrap.state.collectAsState()
    val context = LocalContext.current
    val homeViewModel: HomeViewModel = viewModel()
    var section by rememberSaveable { mutableStateOf(TvSection.HOME) }
    val menuFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { menuFocus.requestFocus() }

    PlatformBackHandler {
        if (section != TvSection.HOME) {
            section = TvSection.HOME
            menuFocus.requestFocus()
        } else if (homeViewModel.onBackPressedOnce()) {
            ActivityStack.getInstance().finishAllActivity()
            ControlManager.get().stopServer()
            (context as? Activity)?.finishAffinity()
        } else {
            PlatformToast.show(context.getString(R.string.toast_press_again_to_exit))
        }
    }

    Row(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface),
    ) {
        Column(
            modifier = Modifier
                .width(200.dp)
                .fillMaxHeight()
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .padding(horizontal = 16.dp, vertical = 32.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "Vplay",
                fontSize = 32.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(start = 16.dp, bottom = 24.dp),
            )
            TvMenuItem(
                label = stringResource(Res.string.tab_home),
                selected = section == TvSection.HOME,
                modifier = Modifier.focusRequester(menuFocus),
                onClick = { section = TvSection.HOME },
            )
            TvMenuItem(stringResource(Res.string.common_search), false) { PageRoute.SEARCH.start(context) }
            TvMenuItem(stringResource(Res.string.common_live), false) {
                context.startActivity(Intent(context, LivePlayActivity::class.java))
            }
            TvSection.entries.filter { it != TvSection.HOME }.forEach { entry ->
                TvMenuItem(stringResource(entry.labelRes), section == entry) { section = entry }
            }
        }
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
        ) {
            when (section) {
                TvSection.HOME -> TvHome(homeViewModel)
                TvSection.RECORDS -> RecordsPageHost()
                TvSection.FOLLOWING -> FollowingPageHost()
                TvSection.SETTINGS -> SettingsPageHost()
            }
        }
    }
    (boot as? AppBootstrap.Boot.Error)?.let { BootErrorDialog(it.msg) }
}

@Composable
private fun TvMenuItem(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val scheme = MaterialTheme.colorScheme
    val background = when {
        focused -> scheme.onSurface
        selected -> scheme.surfaceContainerHighest
        else -> Color.Transparent
    }
    Text(
        text = label,
        fontSize = 22.sp,
        color = if (focused) scheme.surface else scheme.onSurface,
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(background)
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
    )
}
