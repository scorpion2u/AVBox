package com.github.avbox.osc.ui.page

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.github.avbox.osc.ui.MusicPlayerActivity
import com.github.avbox.shared.ui.resources.*
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource

@Composable
fun MiniPlayerBar(vm: MusicTabViewModel, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val snapshot by produceState(vm.miniSnapshot(), vm) {
        while (true) {
            value = vm.miniSnapshot()
            delay(500)
        }
    }
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clickable { MusicPlayerActivity.start(context) },
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        shadowElevation = 4.dp,
    ) {
        Row(
            modifier = Modifier.padding(start = 16.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = snapshot.title,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f),
            )
            MiniButton(Res.drawable.player_ic_prev) { vm.previous() }
            MiniButton(if (snapshot.playing) Res.drawable.player_ic_pause else Res.drawable.player_ic_play) {
                vm.togglePlay()
            }
            MiniButton(Res.drawable.player_ic_next) { vm.next() }
            MiniButton(Res.drawable.player_ic_close) { vm.closeMini() }
        }
    }
}

@Composable
private fun MiniButton(icon: DrawableResource, onClick: () -> Unit) {
    IconButton(onClick = onClick) {
        Icon(painterResource(icon), contentDescription = null, modifier = Modifier.size(20.dp))
    }
}
